package rs.ftn.sep.parking.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.parking.model.ParkingArea;

public interface ParkingAreaRepository extends JpaRepository<ParkingArea, UUID> {

    List<ParkingArea> findByActiveTrueOrderByName();

    Optional<ParkingArea> findByIdAndActiveTrue(UUID id);

    Optional<ParkingArea> findByCode(String code);
}
