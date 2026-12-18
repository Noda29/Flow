package app.flow.learning.domain;

/**
 * Attendance mark of one student at one lesson. The values equal the {@code CHECK} constraint of
 * {@code attendance_records.status}; each status answers how it counts in the percentage, so the summary needs no
 * {@code switch}.
 */
public enum AttendanceStatus {
    /** Was there on time. */
    PRESENT(true, false),
    /** Came, but late: still counts as attended. */
    LATE(true, false),
    /** Missed with a valid reason (illness, olympiad): leaves the percentage untouched. */
    EXCUSED(false, true),
    /** Missed without a reason: lowers the percentage. */
    ABSENT(false, false);

    private final boolean attended;
    private final boolean excused;

    AttendanceStatus(boolean attended, boolean excused) {
        this.attended = attended;
        this.excused = excused;
    }

    /** Whether the student was in the room (present or late). */
    public boolean countsAsAttended() {
        return attended;
    }

    /** Whether the lesson is left out of the percentage altogether. */
    public boolean isExcused() {
        return excused;
    }
}
