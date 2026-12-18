package app.flow.assistant.application;

import app.flow.assistant.domain.StoredRisk;
import java.util.List;

/** A stored risk estimate together with why it is high: up to three short reasons, most important first. */
public record ExplainedRisk(StoredRisk risk, List<String> reasons) {

    public ExplainedRisk {
        if (risk == null) {
            throw new IllegalArgumentException("risk is required");
        }
        reasons = reasons == null ? List.of() : List.copyOf(reasons);
    }
}
