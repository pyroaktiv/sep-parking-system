package rs.ftn.sep.parking.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.parking.model.Zone;

public interface ZoneRepository extends JpaRepository<Zone, UUID> {

    List<Zone> findByActiveTrueOrderByName();

    Optional<Zone> findByIdAndActiveTrue(UUID id);

    Optional<Zone> findByCode(String code);
}
