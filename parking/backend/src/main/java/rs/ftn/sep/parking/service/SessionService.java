package rs.ftn.sep.parking.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import rs.ftn.sep.parking.model.ParkingSession;
import rs.ftn.sep.parking.repository.ParkingSessionRepository;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final ParkingSessionRepository sessions;

    public List<ParkingSession> findActive(UUID userId) {
        return sessions.findByUserIdAndEndsAtAfterOrderByEndsAt(userId, Instant.now());
    }
}
