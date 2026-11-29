package rs.ftn.sep.parking.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.ParkingOrder;

public interface ParkingOrderRepository extends JpaRepository<ParkingOrder, UUID> {

    List<ParkingOrder> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<ParkingOrder> findByUserIdAndStatusOrderByCreatedAtDesc(UUID userId, OrderStatus status);

    Optional<ParkingOrder> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByVehicleIdAndZoneIdAndStatus(UUID vehicleId, UUID zoneId, OrderStatus status);

    boolean existsByVehicleIdAndStatus(UUID vehicleId, OrderStatus status);
}
