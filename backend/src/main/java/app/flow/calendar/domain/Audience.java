package app.flow.calendar.domain;

import java.util.Set;

/**
 * What a viewer may see and publish in the calendar.
 *
 * @param lessonGroupIds lessons of these groups are visible (a student's group, a curator's groups)
 * @param eventGroupIds group events of these groups are visible
 * @param seesOwnTeaching a teacher also sees the lessons they teach
 * @param managedGroupIds the viewer may publish GROUP events for these groups (curator, teacher of the group)
 * @param publishesCollegeEvents the viewer may publish COLLEGE events (administrator)
 */
public record Audience(
        Long userId,
        Set<Long> lessonGroupIds,
        Set<Long> eventGroupIds,
        boolean seesOwnTeaching,
        Set<Long> managedGroupIds,
        boolean publishesCollegeEvents) {

    public Audience {
        lessonGroupIds = Set.copyOf(lessonGroupIds);
        eventGroupIds = Set.copyOf(eventGroupIds);
        managedGroupIds = Set.copyOf(managedGroupIds);
    }
}
