package app.flow.calendar.domain;

/** Who an event is for. */
public enum EventScope {
    /** Only its owner. */
    PERSONAL,
    /** Students and staff of one study group. */
    GROUP,
    /** Everybody in the college. */
    COLLEGE
}
