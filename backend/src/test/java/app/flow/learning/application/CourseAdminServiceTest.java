package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CourseAdminServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final CourseOfferingRepository courses = mock(CourseOfferingRepository.class);
    private final StudyGroupRepository groups = mock(StudyGroupRepository.class);
    private final SubjectRepository subjects = mock(SubjectRepository.class);
    private final StaffDirectory staff = mock(StaffDirectory.class);
    private final CourseAdminService service =
            new CourseAdminService(courses, groups, subjects, staff, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(groups.findById(1L)).thenReturn(Optional.of(new StudyGroup("D-23-2", NOW)));
        when(subjects.findById(2L)).thenReturn(Optional.of(new Subject("UX-UI", NOW)));
        when(courses.save(any(CourseOffering.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void should_createCourseWithTeacherName_when_userIsTeacher() {
        when(staff.requireRole(3L, Role.TEACHER, "преподаватель"))
                .thenReturn(new UserView(3L, "t@flow.kg", "Данияров Азамат", Role.TEACHER, null));

        CourseView view = service.create(1L, 2L, 3L);

        assertThat(view.groupCode()).isEqualTo("D-23-2");
        assertThat(view.subjectName()).isEqualTo("UX-UI");
        assertThat(view.teacherName()).isEqualTo("Данияров Азамат");
    }

    @Test
    void should_notSave_when_userIsNotTeacher() {
        when(staff.requireRole(eq(3L), eq(Role.TEACHER), any()))
                .thenThrow(new IllegalArgumentException("Пользователь 3 не преподаватель"));

        assertThatThrownBy(() -> service.create(1L, 2L, 3L)).isInstanceOf(IllegalArgumentException.class);
        verify(courses, never()).save(any());
    }

    @Test
    void should_throwConflict_when_groupAlreadyStudiesSubject() {
        when(staff.requireRole(3L, Role.TEACHER, "преподаватель"))
                .thenReturn(new UserView(3L, "t@flow.kg", "T", Role.TEACHER, null));
        when(courses.existsByGroupAndSubject(1L, 2L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(1L, 2L, 3L)).isInstanceOf(ConflictException.class);
    }

    @Test
    void should_throwNotFound_when_groupMissing() {
        assertThatThrownBy(() -> service.create(99L, 2L, 3L)).isInstanceOf(NotFoundException.class);
    }
}
