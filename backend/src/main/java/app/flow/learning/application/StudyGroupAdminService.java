package app.flow.learning.application;

import app.flow.identity.domain.Role;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Study groups and their curators (ADMIN only, enforced by the URL rule for /api/admin/**). */
@Service
public class StudyGroupAdminService {

    private final StudyGroupRepository groups;
    private final CourseOfferingRepository courses;
    private final StaffDirectory staff;
    private final Clock clock;

    public StudyGroupAdminService(
            StudyGroupRepository groups, CourseOfferingRepository courses, StaffDirectory staff, Clock clock) {
        this.groups = groups;
        this.courses = courses;
        this.staff = staff;
        this.clock = clock;
    }

    @Transactional
    public GroupView create(String code) {
        if (code != null && groups.existsByCode(normalized(code))) {
            throw new ConflictException("Группа " + code.strip() + " уже существует");
        }
        return GroupView.of(groups.save(new StudyGroup(code, clock.instant())));
    }

    @Transactional
    public GroupView rename(Long groupId, String code) {
        StudyGroup group = require(groupId);
        if (code != null && groups.existsByCodeAndIdNot(normalized(code), groupId)) {
            throw new ConflictException("Группа " + code.strip() + " уже существует");
        }
        group.rename(code);
        return GroupView.of(group);
    }

    /**
     * Deletes an empty group. Students and courses block the deletion (the FKs are ON DELETE RESTRICT); the checks
     * here only turn the database refusal into a readable message.
     */
    @Transactional
    public void delete(Long groupId) {
        StudyGroup group = require(groupId);
        if (staff.hasStudentsInGroup(groupId)) {
            throw new ConflictException("В группе " + group.getCode() + " есть студенты: сначала переведите их");
        }
        if (courses.existsByGroupId(groupId)) {
            throw new ConflictException("У группы " + group.getCode() + " есть курсы: сначала удалите их");
        }
        groups.delete(group);
    }

    @Transactional
    public GroupView assignCurator(Long groupId, Long curatorId) {
        StudyGroup group = require(groupId);
        staff.requireRole(curatorId, Role.CURATOR, "куратор");
        group.assignCurator(curatorId);
        return GroupView.of(group);
    }

    @Transactional
    public GroupView removeCurator(Long groupId) {
        StudyGroup group = require(groupId);
        group.removeCurator();
        return GroupView.of(group);
    }

    /** Whether a group with this code exists; the code is normalized the same way as on creation. */
    @Transactional(readOnly = true)
    public boolean existsByCode(String code) {
        return code != null && groups.existsByCode(normalized(code));
    }

    @Transactional(readOnly = true)
    public PageResult<GroupView> list(int page, int size) {
        return new PageResult<>(groups.findPage(page, size), page, size, groups.count()).map(GroupView::of);
    }

    private StudyGroup require(Long groupId) {
        return groups.findById(groupId).orElseThrow(() -> new NotFoundException("Группа " + groupId + " не найдена"));
    }

    // Same normalization as StudyGroup itself, so "d-23-2" is found as "D-23-2".
    private static String normalized(String code) {
        return code.strip().toUpperCase(Locale.ROOT);
    }
}
