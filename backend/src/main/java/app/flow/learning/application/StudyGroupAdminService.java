package app.flow.learning.application;

import app.flow.identity.domain.Role;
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
    private final StaffDirectory staff;
    private final Clock clock;

    public StudyGroupAdminService(StudyGroupRepository groups, StaffDirectory staff, Clock clock) {
        this.groups = groups;
        this.staff = staff;
        this.clock = clock;
    }

    @Transactional
    public GroupView create(String code) {
        if (code != null && groups.existsByCode(code.strip().toUpperCase(Locale.ROOT))) {
            throw new ConflictException("Группа " + code.strip() + " уже существует");
        }
        return GroupView.of(groups.save(new StudyGroup(code, clock.instant())));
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

    @Transactional(readOnly = true)
    public PageResult<GroupView> list(int page, int size) {
        return new PageResult<>(groups.findPage(page, size), page, size, groups.count()).map(GroupView::of);
    }

    private StudyGroup require(Long groupId) {
        return groups.findById(groupId).orElseThrow(() -> new NotFoundException("Группа " + groupId + " не найдена"));
    }
}
