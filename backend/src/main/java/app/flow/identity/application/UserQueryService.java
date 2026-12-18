package app.flow.identity.application;

import app.flow.identity.domain.UserRepository;
import app.flow.shared.error.NotFoundException;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only user queries. Public entry point of the identity module for other modules. */
@Service
public class UserQueryService {

    private final UserRepository users;

    public UserQueryService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public UserView getById(Long id) {
        return users.findById(id)
                .map(UserView::of)
                .orElseThrow(() -> new NotFoundException("Пользователь " + id + " не найден"));
    }

    /** Batch lookup (one query); unknown ids are simply absent from the result. */
    @Transactional(readOnly = true)
    public List<UserView> findByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return users.findAllById(ids).stream().map(UserView::of).toList();
    }

    @Transactional(readOnly = true)
    public List<Long> findStudentIdsOfGroup(Long groupId) {
        return users.findStudentIdsOfGroup(groupId);
    }

    /** Batch lookup of all students in the given groups (one query); empty input skips the database. */
    @Transactional(readOnly = true)
    public List<UserView> findStudentsByGroupIds(Collection<Long> groupIds) {
        if (groupIds.isEmpty()) {
            return List.of();
        }
        return users.findStudentsByGroupIdIn(groupIds).stream()
                .map(UserView::of)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean hasStudentsInGroup(Long groupId) {
        return users.existsStudentInGroup(groupId);
    }
}
