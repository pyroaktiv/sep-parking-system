package rs.ftn.sep.parking.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.parking.model.ParkingSession;

public interface ParkingSessionRepository extends JpaRepository<ParkingSession, UUID> {

    List<ParkingSession> findByUserIdAndEndsAtAfterOrderByEndsAt(UUID userId, Instant now);

    boolean existsByPlateAndParkingAreaIdAndEndsAtAfter(String plate, UUID zoneId, Instant now);
}
