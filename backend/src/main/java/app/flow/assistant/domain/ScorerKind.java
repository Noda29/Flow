package app.flow.assistant.domain;

/** Which implementation produced a risk score (stored with it, so a fallback is visible). */
public enum ScorerKind {
    RULE_BASED,
    ONNX
}
