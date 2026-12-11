package app.flow.assistant.infra;

import ai.onnxruntime.NodeInfo;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OnnxValue;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;
import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.RiskScorer;
import app.flow.assistant.domain.ScorerKind;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;

/**
 * Risk from the ONNX model trained by the ML team (scikit-learn exported with {@code zipmap=False}, so the
 * probabilities come as a float tensor {@code [n, 2]}; column 1 is "missed the deadline").
 *
 * <p>Never throws while loading: without a model file, with a model that does not match the feature contract, or
 * when the native library cannot be loaded, it is simply {@linkplain #isAvailable() unavailable} and
 * {@code FallbackRiskScorer} uses the rules. The native ONNX library is only loaded when a model file exists.
 */
public class OnnxRiskScorer implements RiskScorer, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(OnnxRiskScorer.class);

    private final OrtEnvironment environment;
    private final OrtSession session;
    private final String inputName;
    private final String probabilityOutput;

    private OnnxRiskScorer(OrtEnvironment environment, OrtSession session, String inputName, String probabilityOutput) {
        this.environment = environment;
        this.session = session;
        this.inputName = inputName;
        this.probabilityOutput = probabilityOutput;
    }

    /** A scorer for the model at {@code model}, or an unavailable one if it is missing or unusable. */
    public static OnnxRiskScorer load(Resource model, String probabilityOutput) {
        if (model == null || !model.exists()) {
            log.info("No risk model at {}: the rule-based scorer will be used", model);
            return unavailable();
        }
        OrtSession session = null;
        try (InputStream in = model.getInputStream()) {
            OrtEnvironment environment = OrtEnvironment.getEnvironment();
            session = environment.createSession(in.readAllBytes());
            String input = session.getInputNames().iterator().next();
            requireFeatureCount(session.getInputInfo().get(input));
            if (!session.getOutputNames().contains(probabilityOutput)) {
                throw new IllegalStateException(
                        "model has no output '" + probabilityOutput + "', only " + session.getOutputNames());
            }
            log.info("Risk model loaded from {} (input '{}', output '{}')", model, input, probabilityOutput);
            return new OnnxRiskScorer(environment, session, input, probabilityOutput);
        } catch (IOException | OrtException | RuntimeException | LinkageError ex) {
            // LinkageError: the native ONNX library cannot be loaded on this machine (e.g. a missing system
            // runtime on Windows). It is an Error, not an Exception, but must not stop the application either.
            log.warn("Risk model at {} cannot be used, falling back to rules: {}", model, ex.toString());
            closeQuietly(session);
            return unavailable();
        }
    }

    static OnnxRiskScorer unavailable() {
        return new OnnxRiskScorer(null, null, null, null);
    }

    @Override
    public boolean isAvailable() {
        return session != null;
    }

    @Override
    public RiskScore score(RiskFeatures features) {
        if (session == null) {
            throw new IllegalStateException("risk model is not loaded");
        }
        try (OnnxTensor input = OnnxTensor.createTensor(environment, new float[][] {features.toArray()});
                OrtSession.Result result = session.run(Map.of(inputName, input))) {
            OnnxValue output = result.get(probabilityOutput)
                    .orElseThrow(() -> new IllegalStateException("no output " + probabilityOutput));
            float[][] probabilities = (float[][]) output.getValue();
            return RiskScore.of(clamp(probabilities[0][1]), ScorerKind.ONNX);
        } catch (OrtException ex) {
            throw new IllegalStateException("ONNX inference failed", ex);
        }
    }

    @Override
    public void close() {
        closeQuietly(session);
    }

    // The last input dimension must equal the number of features (-1 = dynamic is accepted).
    private static void requireFeatureCount(NodeInfo input) {
        if (input.getInfo() instanceof TensorInfo tensor) {
            long[] shape = tensor.getShape();
            long features = shape[shape.length - 1];
            if (features != -1 && features != RiskFeatures.NAMES.size()) {
                throw new IllegalStateException(
                        "model expects " + features + " features, the contract has " + RiskFeatures.NAMES.size());
            }
        }
    }

    // Float rounding inside the model can step a hair outside [0, 1].
    private static double clamp(double probability) {
        return Math.max(0, Math.min(1, probability));
    }

    private static void closeQuietly(OrtSession session) {
        if (session != null) {
            try {
                session.close();
            } catch (OrtException ex) {
                log.debug("Closing the ONNX session failed", ex);
            }
        }
    }
}
