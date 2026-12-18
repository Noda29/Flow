package app.flow.assistant.domain;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The curator's «Радар рисков»: students ordered from the most to the least urgent plus counters per status.
 *
 * <p>Order: {@link StudentRiskStatus} (CRITICAL → ATTENTION → OK), then the highest task risk (descending), then the
 * name in Russian alphabetical order, then the id, so equal students never swap places between requests.
 */
public record RiskRadar(List<Entry> students, Summary summary) {

    /** One student of the radar. */
    public record Entry(Long studentId, String fullName, String email, String groupCode, StudentRiskSignals signals) {

        public Entry {
            if (studentId == null || signals == null) {
                throw new IllegalArgumentException("studentId and signals are required");
            }
            fullName = fullName == null ? "" : fullName;
        }

        public StudentRiskStatus status() {
            return signals.status();
        }

        public List<String> factors() {
            return signals.factors();
        }
    }

    /** Counters for the header of the radar. */
    public record Summary(int totalStudents, int criticalCount, int attentionCount, int okCount) {}

    public RiskRadar {
        students = List.copyOf(students);
    }

    public static RiskRadar of(List<Entry> entries) {
        Collator russian = Collator.getInstance(Locale.forLanguageTag("ru"));
        List<Entry> sorted = entries.stream()
                .sorted(Comparator.comparing(Entry::status)
                        .thenComparing(Comparator.comparingDouble(
                                        (Entry e) -> e.signals().maxRiskProbability())
                                .reversed())
                        .thenComparing(Entry::fullName, russian)
                        .thenComparing(Entry::studentId))
                .toList();
        return new RiskRadar(
                sorted,
                new Summary(
                        sorted.size(),
                        count(sorted, StudentRiskStatus.CRITICAL),
                        count(sorted, StudentRiskStatus.ATTENTION),
                        count(sorted, StudentRiskStatus.OK)));
    }

    private static int count(List<Entry> entries, StudentRiskStatus status) {
        return (int) entries.stream().filter(e -> e.status() == status).count();
    }
}
