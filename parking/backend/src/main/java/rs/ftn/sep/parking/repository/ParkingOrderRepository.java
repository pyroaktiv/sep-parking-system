package rs.ftn.sep.parking.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.ParkingOrder;

public interface ParkingOrderRepository extends JpaRepository<ParkingOrder, UUID> {

    List<ParkingOrder> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<ParkingOrder> findByUserIdAndStatusOrderByCreatedAtDesc(UUID userId, OrderStatus status);

    Optional<ParkingOrder> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByPlateAndParkingAreaIdAndStatus(String plate, UUID zoneId, OrderStatus status);

    @Query("select o.id from ParkingOrder o where o.status = rs.ftn.sep.parking.model.OrderStatus.PENDING "
            + "and o.expiresAt < :now order by o.expiresAt")
    List<UUID> findOverdueIds(Instant now);

    @Query("select o.id from ParkingOrder o where o.refundStatus = rs.ftn.sep.parking.model.RefundStatus.REQUESTED "
            + "order by o.updatedAt")
    List<UUID> findRefundRequestedIds();
}
