package rs.ftn.sep.psp.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.psp.model.PspUser;
import rs.ftn.sep.psp.model.Role;

public interface PspUserRepository extends JpaRepository<PspUser, UUID> {

    Optional<PspUser> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByRole(Role role);

    List<PspUser> findByClientIdOrderByUsername(UUID clientId);
}
