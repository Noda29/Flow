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
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StudyGroupAdminServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final StudyGroupRepository groups = mock(StudyGroupRepository.class);
    private final CourseOfferingRepository courses = mock(CourseOfferingRepository.class);
    private final StaffDirectory staff = mock(StaffDirectory.class);
    private final StudyGroupAdminService service =
            new StudyGroupAdminService(groups, courses, staff, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void should_renameWithNormalizedCode_when_codeFree() {
        StudyGroup group = new StudyGroup("D-23-2", NOW);
        when(groups.findById(1L)).thenReturn(Optional.of(group));

        assertThat(service.rename(1L, " d-23-3 ").code()).isEqualTo("D-23-3");
    }

    @Test
    void should_throwConflictAndKeepCode_when_renamingToCodeOfAnotherGroup() {
        StudyGroup group = new StudyGroup("D-23-2", NOW);
        when(groups.findById(1L)).thenReturn(Optional.of(group));
        when(groups.existsByCodeAndIdNot("D-23-1", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.rename(1L, "d-23-1")).isInstanceOf(ConflictException.class);
        assertThat(group.getCode()).isEqualTo("D-23-2");
    }

    @Test
    void should_refuseDeletion_when_groupHasStudents() {
        when(groups.findById(1L)).thenReturn(Optional.of(new StudyGroup("D-23-2", NOW)));
        when(staff.hasStudentsInGroup(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("студенты");
        verify(groups, never()).delete(any());
    }

    @Test
    void should_refuseDeletion_when_groupHasCourses() {
        when(groups.findById(1L)).thenReturn(Optional.of(new StudyGroup("D-23-2", NOW)));
        when(courses.existsByGroupId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("курсы");
        verify(groups, never()).delete(any());
    }

    @Test
    void should_deleteGroup_when_groupEmpty() {
        StudyGroup group = new StudyGroup("D-23-2", NOW);
        when(groups.findById(1L)).thenReturn(Optional.of(group));

        service.delete(1L);

        verify(groups).delete(group);
    }

    @Test
    void should_throwNotFound_when_deletingMissingGroup() {
        when(groups.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void should_throwConflict_when_codeExistsInAnotherCase() {
        when(groups.existsByCode("D-23-2")).thenReturn(true);

        assertThatThrownBy(() -> service.create(" d-23-2 ")).isInstanceOf(ConflictException.class);
        verify(groups, never()).save(any());
    }

    @Test
    void should_findGroupByNormalizedCode_when_checkingExistence() {
        when(groups.existsByCode("D-23-2")).thenReturn(true);

        assertThat(service.existsByCode(" d-23-2 ")).isTrue();
        assertThat(service.existsByCode("D-99-9")).isFalse();
        assertThat(service.existsByCode(null)).isFalse();
    }

    @Test
    void should_assignCurator_when_userIsCurator() {
        StudyGroup group = new StudyGroup("D-23-2", NOW);
        when(groups.findById(1L)).thenReturn(Optional.of(group));
        when(staff.requireRole(5L, Role.CURATOR, "куратор"))
                .thenReturn(new UserView(5L, "c@flow.kg", "Куратор", Role.CURATOR, null));

        assertThat(service.assignCurator(1L, 5L).curatorId()).isEqualTo(5L);
    }

    @Test
    void should_keepGroupUnchanged_when_userIsNotCurator() {
        StudyGroup group = new StudyGroup("D-23-2", NOW);
        when(groups.findById(1L)).thenReturn(Optional.of(group));
        when(staff.requireRole(eq(6L), eq(Role.CURATOR), any())).thenThrow(new IllegalArgumentException("не куратор"));

        assertThatThrownBy(() -> service.assignCurator(1L, 6L)).isInstanceOf(IllegalArgumentException.class);
        assertThat(group.getCuratorId()).isNull();
    }
}
