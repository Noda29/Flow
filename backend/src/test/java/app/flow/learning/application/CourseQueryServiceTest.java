package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.shared.error.NotFoundException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * {@code isGradedLessonOf} guards which lesson a teacher task may grade (tasks module): only a lab or an exam of the
 * same course. The database enforces "same course" too (composite FK), this check gives a clear 400 first.
 */
class CourseQueryServiceTest {

    private static final long COURSE = 10L;
    private static final long OTHER_COURSE = 11L;

    private final CourseOfferingRepository courses = mock(CourseOfferingRepository.class);
    private final LessonRepository lessons = mock(LessonRepository.class);
    private final StaffDirectory staff = mock(StaffDirectory.class);
    private final CourseQueryService service =
            new CourseQueryService(courses, lessons, mock(StudyGroupRepository.class), staff);

    @Test
    void should_accept_when_gradedLessonOfSameCourse() {
        givenLesson(true, COURSE);

        assertThat(service.isGradedLessonOf(1L, COURSE)).isTrue();
    }

    @Test
    void should_refuse_when_gradedLessonOfAnotherCourse() {
        givenLesson(true, OTHER_COURSE);

        assertThat(service.isGradedLessonOf(1L, COURSE)).isFalse();
    }

    @Test
    void should_refuse_when_lessonIsNotGraded() {
        givenLesson(false, COURSE);

        assertThat(service.isGradedLessonOf(1L, COURSE)).isFalse();
    }

    @Test
    void should_refuse_when_lessonMissing() {
        when(lessons.findById(1L)).thenReturn(Optional.empty());

        assertThat(service.isGradedLessonOf(1L, COURSE)).isFalse();
    }

    @Test
    void should_throwNotFound_when_courseMissing() {
        when(courses.findByIds(any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.getById(99L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("99");
    }

    /** Lesson 1, a lab/exam ({@code graded}) or a lecture/practice, of course {@code courseId}. */
    private void givenLesson(boolean graded, long courseId) {
        CourseOffering course = mock(CourseOffering.class);
        when(course.getId()).thenReturn(courseId);
        Lesson lesson = mock(Lesson.class);
        when(lesson.isGraded()).thenReturn(graded);
        when(lesson.getCourse()).thenReturn(course);
        when(lessons.findById(1L)).thenReturn(Optional.of(lesson));
    }
}
