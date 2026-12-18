package app.flow.identity.infra;

import app.flow.identity.domain.Role;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.User;
import app.flow.identity.domain.UserRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data implementation of the {@link UserRepository} port. Spring generates the class at runtime;
 * {@code save} and {@code findById} come from {@link JpaRepository}.
 *
 * <p>Email queries use {@code lower(email)} so PostgreSQL can serve them from the {@code ux_users_email_lower} index.
 */
interface JpaUserRepository extends JpaRepository<User, Long>, UserRepository {

    @Override
    @Query("select u from User u where lower(u.email) = lower(:email)")
    Optional<User> findByEmail(@Param("email") String email);

    @Override
    @Query("select count(u) > 0 from User u where lower(u.email) = lower(:email)")
    boolean existsByEmail(@Param("email") String email);

    // The role is the SINGLE_TABLE discriminator, not a mapped attribute, so JPQL cannot filter on it: native SQL.
    @Override
    @Query(value = "SELECT EXISTS (SELECT 1 FROM users WHERE role = :#{#role.name()})", nativeQuery = true)
    boolean existsByRole(@Param("role") Role role);

    @Override
    @Query("select count(s) > 0 from Student s where s.groupId = :groupId")
    boolean existsStudentInGroup(@Param("groupId") Long groupId);

    @Override
    @Query("select s.id from Student s where s.groupId = :groupId order by s.id")
    List<Long> findStudentIdsOfGroup(@Param("groupId") Long groupId);

    @Override
    @Query("select s from Student s where s.groupId in :groupIds order by s.id")
    List<Student> findStudentsByGroupIdIn(@Param("groupIds") Collection<Long> groupIds);
}
