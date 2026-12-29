package rs.ftn.sep.bank.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import rs.ftn.sep.bank.model.Account;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByAccountNumber(String accountNumber);

    List<Account> findByCustomerIdOrderByAccountNumber(UUID customerId);

    Optional<Account> findByIdAndCustomerId(UUID id, UUID customerId);

    @Modifying
    @Query("update Account a set a.available = a.available - :amount "
            + "where a.id = :id and a.available >= :amount")
    int reserve(UUID id, long amount);

    @Modifying
    @Query("update Account a set a.available = a.available + :amount where a.id = :id")
    int credit(UUID id, long amount);
}
