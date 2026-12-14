package app.flow.tasks.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.flow.learning.application.CourseQueryService;
import app.flow.learning.application.CourseView;
import app.flow.shared.error.ForbiddenException;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LearningGatewayTest {

    private static final long COURSE = 44L;
    private static final long GROUP = 11L;
    private static final long TEACHER = 3L;
    private static final long CURATOR = 5L;
    private static final CourseView COURSE_VIEW =
            new CourseView(COURSE, GROUP, "D-23-2", 22L, "UX-UI", TEACHER, "Преподаватель");

    private final CourseQueryService courses = mock(CourseQueryService.class);
    private final LearningGateway gateway = new LearningGateway(courses);

    LearningGatewayTest() {
        when(courses.getById(COURSE)).thenReturn(COURSE_VIEW);
    }

    @Test
    void should_allow_when_userTeachesCourse() {
        assertThat(gateway.requireTaughtOrCuratedBy(COURSE, TEACHER)).isEqualTo(COURSE_VIEW);
    }

    @Test
    void should_allow_when_userCuratesCourseGroup() {
        when(courses.groupIdsCuratedBy(CURATOR)).thenReturn(Set.of(GROUP));

        assertThat(gateway.requireTaughtOrCuratedBy(COURSE, CURATOR)).isEqualTo(COURSE_VIEW);
    }

    @Test
    void should_refuse_when_userCuratesOtherGroup() {
        when(courses.groupIdsCuratedBy(CURATOR)).thenReturn(Set.of(99L));

        assertThatThrownBy(() -> gateway.requireTaughtOrCuratedBy(COURSE, CURATOR))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void should_refuse_when_userIsNeitherTeacherNorCurator() {
        when(courses.groupIdsCuratedBy(7L)).thenReturn(Set.of());

        assertThatThrownBy(() -> gateway.requireTaughtOrCuratedBy(COURSE, 7L)).isInstanceOf(ForbiddenException.class);
    }
}
