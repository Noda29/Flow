package app.flow.learning.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CourseOfferingTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final StudyGroup group = new StudyGroup("D-23-2", NOW);
    private final Subject subject = new Subject("UX-UI", NOW);

    @Test
    void should_keepGroupSubjectAndTeacher_when_created() {
        CourseOffering course = new CourseOffering(group, subject, 3L, NOW);

        assertThat(course.getGroup()).isSameAs(group);
        assertThat(course.getSubject()).isSameAs(subject);
        assertThat(course.isTaughtBy(3L)).isTrue();
        assertThat(course.isTaughtBy(4L)).isFalse();
    }

    @Test
    void should_rejectCreation_when_teacherMissing() {
        assertThatThrownBy(() -> new CourseOffering(group, subject, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("teacherId");
    }

    @Test
    void should_rejectCreation_when_groupOrSubjectMissing() {
        assertThatThrownBy(() -> new CourseOffering(null, subject, 3L, NOW)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new CourseOffering(group, null, 3L, NOW)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void should_changeTeacher_when_reassigned() {
        CourseOffering course = new CourseOffering(group, subject, 3L, NOW);

        course.reassignTo(4L);

        assertThat(course.getTeacherId()).isEqualTo(4L);
    }

    @Test
    void should_keepTeacher_when_reassignTargetNull() {
        CourseOffering course = new CourseOffering(group, subject, 3L, NOW);

        assertThatThrownBy(() -> course.reassignTo(null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(course.getTeacherId()).isEqualTo(3L);
    }
}
