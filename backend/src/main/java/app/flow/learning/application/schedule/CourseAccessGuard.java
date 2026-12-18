package app.flow.learning.application.schedule;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.domain.CourseOffering;
import app.flow.shared.error.ForbiddenException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Who may read and who may change the content of a course. Reading reuses the per-role {@link ScheduleScopePolicy}
 * strategies, so "may open the course" means exactly "sees it in the schedule and in my courses"; there is no second
 * copy of the role rules. Changing is allowed only to the teacher of the course.
 */
@Component
public class CourseAccessGuard {

    private final Map<Role, ScheduleScopePolicy> policies = new EnumMap<>(Role.class);

    CourseAccessGuard(List<ScheduleScopePolicy> policies) {
        policies.forEach(policy -> this.policies.put(policy.role(), policy));
    }

    /** Student of the group, teacher of the course, curator of the group or an administrator; otherwise 403. */
    public void requireReader(UserView viewer, CourseOffering course) {
        ScheduleScope scope = policies.get(viewer.role())
                .courseScope(viewer, course.getGroup().getId());
        if (!scope.covers(course)) {
            throw new ForbiddenException("Нет доступа к курсу " + course.getId());
        }
    }

    /**
     * Records about the whole group of the course (e.g. attendance of every student): a reader of the course whose
     * role may see other students' records, i.e. the teacher of the course, the curator of the group or an
     * administrator; otherwise 403.
     */
    public void requireGroupRecordsReader(UserView viewer, CourseOffering course) {
        ScheduleScopePolicy policy = policies.get(viewer.role());
        if (!policy.seesGroupRecords()) {
            throw new ForbiddenException("Данные всей группы видят преподаватель курса, куратор и администратор");
        }
        requireReader(viewer, course);
    }

    /** Only the teacher of this course; otherwise 403. The role needs no lookup: the DB keeps teacher_id a TEACHER. */
    public void requireTeacher(Long viewerId, CourseOffering course) {
        if (!course.isTaughtBy(viewerId)) {
            throw new ForbiddenException("Изменять данные курса может только преподаватель курса");
        }
    }
}
