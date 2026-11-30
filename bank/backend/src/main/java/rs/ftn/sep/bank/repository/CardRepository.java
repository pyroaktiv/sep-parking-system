package rs.ftn.sep.bank.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.bank.model.Card;

public interface CardRepository extends JpaRepository<Card, UUID> {

    Optional<Card> findByPanHash(byte[] panHash);
}
