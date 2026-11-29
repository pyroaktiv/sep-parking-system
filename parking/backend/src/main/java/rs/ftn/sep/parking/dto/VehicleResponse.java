package rs.ftn.sep.parking.dto;

import java.util.UUID;
import rs.ftn.sep.parking.model.Vehicle;

public record VehicleResponse(UUID id, String plate) {

    public static VehicleResponse from(Vehicle vehicle) {
        return new VehicleResponse(vehicle.getId(), vehicle.getPlate());
    }
}
