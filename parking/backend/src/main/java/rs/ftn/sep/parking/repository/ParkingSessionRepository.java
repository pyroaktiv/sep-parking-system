package rs.ftn.sep.parking.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.parking.model.ParkingSession;

public interface ParkingSessionRepository extends JpaRepository<ParkingSession, UUID> {

    List<ParkingSession> findByUserIdAndEndsAtAfterOrderByEndsAt(UUID userId, Instant now);

    boolean existsByPlateAndParkingAreaIdAndEndsAtAfter(String plate, UUID zoneId, Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ParkingSession s where s.id = :id and s.user.id = :userId")
    Optional<ParkingSession> findForUpdate(UUID id, UUID userId);

    @Query("select s from ParkingSession s join fetch s.user join fetch s.parkingArea "
            + "where s.notifiedAt is null and s.endsAt > :now and s.endsAt <= :limit order by s.endsAt")
    List<ParkingSession> findToNotify(Instant now, Instant limit);

    @Transactional
    @Modifying
    @Query("update ParkingSession s set s.notifiedAt = :now where s.id = :id and s.endsAt = :endsAt")
    int markNotified(UUID id, Instant endsAt, Instant now);
}
