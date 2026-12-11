package app.flow.assistant.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import app.flow.assistant.domain.RiskFeatures;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;

/**
 * Golden test required by CLAUDE.md: Java ONNX inference must reproduce the probabilities computed in Python on
 * {@code ml/golden/golden.json} within 1e-4. Both files come from the ML team; until they exist the test is skipped
 * (reported as skipped, not passed).
 *
 * <p>Expected golden format: {@code [{"features": [10 numbers in RiskFeatures.NAMES order], "probability": p}, ...]}.
 */
class OnnxRiskScorerGoldenTest {

    private static final Path MODEL = Path.of("src/main/resources/models/risk.onnx");
    private static final Path GOLDEN = Path.of("../ml/golden/golden.json");
    private static final double EPSILON = 1e-4;

    @Test
    void should_matchPythonProbabilities_when_modelAndGoldenFilePresent() throws IOException {
        assumeTrue(Files.exists(MODEL), "no model yet: " + MODEL.toAbsolutePath());
        assumeTrue(Files.exists(GOLDEN), "no golden file yet: " + GOLDEN.toAbsolutePath());

        String json = Files.readString(GOLDEN);
        List<List<Number>> features = JsonPath.read(json, "$[*].features");
        List<Number> expected = JsonPath.read(json, "$[*].probability");

        try (OnnxRiskScorer scorer = OnnxRiskScorer.load(new FileSystemResource(MODEL), "output_probability")) {
            assertThat(scorer.isAvailable())
                    .as("model loads and matches the feature contract")
                    .isTrue();
            assertThat(features).isNotEmpty().hasSameSizeAs(expected);
            for (int i = 0; i < features.size(); i++) {
                double[] values = features.get(i).stream()
                        .mapToDouble(Number::doubleValue)
                        .toArray();
                double actual = scorer.score(RiskFeatures.of((long) i, values)).probability();
                assertThat(actual).as("row %d", i).isCloseTo(expected.get(i).doubleValue(), within(EPSILON));
            }
        }
    }
}
