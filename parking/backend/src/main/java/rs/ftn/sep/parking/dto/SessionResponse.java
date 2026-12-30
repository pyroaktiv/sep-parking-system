package rs.ftn.sep.parking.dto;

import java.time.Instant;
import java.util.UUID;
import rs.ftn.sep.parking.model.ParkingSession;

public record SessionResponse(UUID id, String zoneName, String zoneColor, String plate, Instant startsAt, Instant endsAt,
                              ExtensionOffer extension) {

    public static SessionResponse from(ParkingSession s, ExtensionOffer extension) {
        return new SessionResponse(s.getId(), s.getParkingArea().getName(), s.getParkingArea().getColor(),
                s.getPlate(), s.getStartsAt(), s.getEndsAt(), extension);
    }
}
