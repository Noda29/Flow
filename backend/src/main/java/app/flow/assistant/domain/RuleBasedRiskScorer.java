package app.flow.assistant.domain;

/**
 * Explainable rules, used when the ONNX model is missing or fails. Each rule adds points to a score that a logistic
 * function turns into a probability, so every number below can be read as "this makes missing more/less likely".
 *
 * <p>Fixed cases: accepted work has no risk left; open work past its deadline has already missed it.
 */
public class RuleBasedRiskScorer implements RiskScorer {

    static final double BASE = -1.5;

    @Override
    public RiskScore score(RiskFeatures f) {
        if (f.isDone()) {
            return RiskScore.of(0, ScorerKind.RULE_BASED);
        }
        if (f.hoursLeft() < 0) {
            return RiskScore.of(1, ScorerKind.RULE_BASED);
        }
        double points = BASE;
        // Time pressure.
        if (f.hoursLeft() < 24) {
            points += 1.5;
        } else if (f.hoursLeft() < 72) {
            points += 0.8;
        }
        // Progress: not started is risky, handed in is nearly safe.
        if (f.statusRank() == 0) {
            points += f.hoursLeft() < 72 ? 1.2 : 0.4;
        } else if (f.statusRank() == 2) {
            points -= 1.5;
        }
        // Stuck "in progress" for more than three days.
        if (f.statusRank() == 1 && f.hoursInStatus() > 72) {
            points += 0.4;
        }
        // Workload around the same deadline, capped so one busy week does not dominate.
        points += 0.3 * Math.min(f.parallelLoad(), 5);
        // The student's own history.
        points += 2.0 * f.pastLateRatio();
        points += 1.0 * (1 - f.pastScoreRatio());
        // Team work depends on others.
        points += 0.2 * f.isGroup();
        // Engagement: missed lessons (1.0 = attended everything, the default without marks) and a recent run of
        // absences, capped like the load. Both add nothing for a student who attends.
        points += 1.5 * (1 - f.attendanceRate30d());
        points += 0.2 * Math.min(f.recentAbsentCount(), 5);
        // Work sent back by the teacher has to be redone before the same deadline.
        points += 0.4 * Math.min(f.reworkCount(), 3);
        return RiskScore.of(sigmoid(points), ScorerKind.RULE_BASED);
    }

    private static double sigmoid(double x) {
        return 1 / (1 + Math.exp(-x));
    }
}
