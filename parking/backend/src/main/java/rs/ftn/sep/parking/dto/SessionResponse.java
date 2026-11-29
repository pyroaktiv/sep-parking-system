package rs.ftn.sep.parking.dto;

import java.time.Instant;
import java.util.UUID;
import rs.ftn.sep.parking.model.ParkingSession;

public record SessionResponse(UUID id, String zoneName, String zoneColor, String plate, Instant startsAt, Instant endsAt) {

    public static SessionResponse from(ParkingSession s) {
        return new SessionResponse(s.getId(), s.getZone().getName(), s.getZone().getColor(),
                s.getVehicle().getPlate(), s.getStartsAt(), s.getEndsAt());
    }
}
