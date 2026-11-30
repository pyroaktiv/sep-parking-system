package rs.ftn.sep.bank.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.bank.model.Partner;

public interface PartnerRepository extends JpaRepository<Partner, UUID> {

    Optional<Partner> findByCode(String code);
}
