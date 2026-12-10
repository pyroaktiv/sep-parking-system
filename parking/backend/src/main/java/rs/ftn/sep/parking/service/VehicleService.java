package rs.ftn.sep.parking.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.Plate;
import rs.ftn.sep.parking.model.Vehicle;
import rs.ftn.sep.parking.repository.AppUserRepository;
import rs.ftn.sep.parking.repository.VehicleRepository;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleRepository vehicles;
    private final AppUserRepository users;

    public List<Vehicle> findAll(UUID userId) {
        return vehicles.findByUserIdOrderByPlate(userId);
    }

    public Vehicle add(UUID userId, String rawPlate) {
        String plate = Plate.normalize(rawPlate);
        if (vehicles.existsByUserIdAndPlate(userId, plate)) {
            throw vehicleExists();
        }
        Vehicle vehicle = new Vehicle();
        vehicle.setUser(users.getReferenceById(userId));
        vehicle.setPlate(plate);
        try {
            return vehicles.saveAndFlush(vehicle);
        } catch (DataIntegrityViolationException e) {
            throw vehicleExists();
        }
    }

    public void remove(UUID userId, UUID vehicleId) {
        Vehicle vehicle = vehicles.findByIdAndUserId(vehicleId, userId)
                .orElseThrow(() -> ApiException.notFound("Vozilo"));
        vehicles.delete(vehicle);
    }

    private static ApiException vehicleExists() {
        return ApiException.conflict("VEHICLE_EXISTS", "Vozilo sa ovom oznakom je već dodato.");
    }
}
