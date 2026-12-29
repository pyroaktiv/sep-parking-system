package rs.ftn.sep.psp.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import rs.ftn.sep.psp.model.PspUser;
import rs.ftn.sep.psp.model.Role;

public interface PspUserRepository extends JpaRepository<PspUser, UUID> {

    Optional<PspUser> findByUsername(String username);

    /** Zaključan red: istovremene prijave na isti nalog idu jedna po jedna. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from PspUser u where u.username = :username")
    Optional<PspUser> lockByUsername(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from PspUser u where u.id = :id")
    Optional<PspUser> lockById(UUID id);

    List<PspUser> findAllByOrderByRoleAscUsernameAsc();

    boolean existsByUsername(String username);

    boolean existsByRole(Role role);

    List<PspUser> findByClientIdOrderByUsername(UUID clientId);
}
