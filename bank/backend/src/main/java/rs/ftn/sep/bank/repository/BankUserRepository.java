package rs.ftn.sep.bank.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.bank.model.BankUser;

public interface BankUserRepository extends JpaRepository<BankUser, UUID> {

    Optional<BankUser> findByUsername(String username);
}
