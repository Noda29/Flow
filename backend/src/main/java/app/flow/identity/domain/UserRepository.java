package app.flow.identity.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Domain port for storing users. The application layer depends on this interface only; the implementation lives in
 * {@code identity.infra} (Spring Data JPA), so the domain stays free of Spring.
 */
public interface UserRepository {

    <U extends User> U save(U user);

    Optional<User> findById(Long id);

    /** Case-insensitive lookup by login email. */
    Optional<User> findByEmail(String email);

    /** Case-insensitive check, mirrors the {@code ux_users_email_lower} unique index. */
    boolean existsByEmail(String email);

    long count();

    /** Whether at least one account of the given role exists (checks the {@code users.role} discriminator). */
    boolean existsByRole(Role role);

    List<User> findAllById(Iterable<Long> ids);

    /** Whether at least one student belongs to the group (the FK users.group_id is ON DELETE RESTRICT). */
    boolean existsStudentInGroup(Long groupId);

    /** Ids of all students of the group, ascending. */
    List<Long> findStudentIdsOfGroup(Long groupId);

    /** All students belonging to any of the given groups, ordered by id, in one query. */
    List<Student> findStudentsByGroupIdIn(Collection<Long> groupIds);
}
