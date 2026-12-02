package rs.ftn.sep.parking.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.parking.model.Vehicle;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    List<Vehicle> findByOwnerIdAndDeletedAtIsNullOrderByPlate(UUID ownerId);

    Optional<Vehicle> findByIdAndOwnerIdAndDeletedAtIsNull(UUID id, UUID ownerId);

    boolean existsByOwnerIdAndPlateNormalizedAndDeletedAtIsNull(UUID ownerId, String plateNormalized);
}
