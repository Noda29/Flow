package app.flow.learning.application.schedule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.shared.error.ForbiddenException;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Who may see which part of the timetable: one nested class per role policy. */
class ScheduleScopePoliciesTest {

    @Nested
    class Student {
        private final StudentSchedulePolicy policy = new StudentSchedulePolicy();
        private final UserView student = new UserView(10L, "s@flow.kg", "Студент", Role.STUDENT, 7L);

        @Test
        void should_seeOwnGroup_when_noGroupRequested() {
            assertThat(policy.resolve(student, null)).isEqualTo(ScheduleScope.groups(Set.of(7L)));
        }

        @Test
        void should_seeOwnGroup_when_ownGroupRequested() {
            assertThat(policy.resolve(student, 7L)).isEqualTo(ScheduleScope.groups(Set.of(7L)));
        }

        @Test
        void should_beForbidden_when_otherGroupRequested() {
            assertThatThrownBy(() -> policy.resolve(student, 8L)).isInstanceOf(ForbiddenException.class);
        }
    }

    @Nested
    class Teacher {
        private final TeacherSchedulePolicy policy = new TeacherSchedulePolicy();
        private final UserView teacher = new UserView(20L, "t@flow.kg", "Преподаватель", Role.TEACHER, null);

        @Test
        void should_seeOwnLessons_when_noGroupRequested() {
            assertThat(policy.resolve(teacher, null)).isEqualTo(ScheduleScope.teacher(20L));
        }

        @Test
        void should_beForbidden_when_groupRequested() {
            assertThatThrownBy(() -> policy.resolve(teacher, 7L)).isInstanceOf(ForbiddenException.class);
        }
    }

    @Nested
    class Curator {
        private final StudyGroupRepository groups = mock(StudyGroupRepository.class);
        private final CuratorSchedulePolicy policy = new CuratorSchedulePolicy(groups);
        private final UserView curator = new UserView(30L, "c@flow.kg", "Куратор", Role.CURATOR, null);

        Curator() {
            when(groups.findByCuratorId(30L)).thenReturn(List.of(group(7L), group(9L)));
        }

        @Test
        void should_seeAllCuratedGroups_when_noGroupRequested() {
            assertThat(policy.resolve(curator, null)).isEqualTo(ScheduleScope.groups(Set.of(7L, 9L)));
        }

        @Test
        void should_seeOneGroup_when_curatedGroupRequested() {
            assertThat(policy.resolve(curator, 9L)).isEqualTo(ScheduleScope.groups(Set.of(9L)));
        }

        @Test
        void should_beForbidden_when_foreignGroupRequested() {
            assertThatThrownBy(() -> policy.resolve(curator, 8L)).isInstanceOf(ForbiddenException.class);
        }
    }

    @Nested
    class Admin {
        private final AdminSchedulePolicy policy = new AdminSchedulePolicy();
        private final UserView admin = new UserView(1L, "a@flow.kg", "Админ", Role.ADMIN, null);

        @Test
        void should_seeAnyGroup_when_groupRequested() {
            assertThat(policy.resolve(admin, 8L)).isEqualTo(ScheduleScope.groups(Set.of(8L)));
        }

        @Test
        void should_requireGroup_when_noneRequested() {
            assertThatThrownBy(() -> policy.resolve(admin, null)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    private static StudyGroup group(long id) {
        StudyGroup group = new StudyGroup("G-" + id, Instant.parse("2026-12-11T09:00:00Z"));
        try {
            Field field = StudyGroup.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(group, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return group;
    }
}
