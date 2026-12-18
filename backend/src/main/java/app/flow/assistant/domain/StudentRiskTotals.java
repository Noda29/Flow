package app.flow.assistant.domain;

/** Stored risk of one student's open tasks, aggregated: how many are HIGH and the highest probability. */
public record StudentRiskTotals(int highRiskTasksCount, double maxRiskProbability) {

    public static final StudentRiskTotals NONE = new StudentRiskTotals(0, 0);
}
