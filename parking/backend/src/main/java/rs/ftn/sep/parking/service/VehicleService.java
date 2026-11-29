package rs.ftn.sep.parking.service;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.Vehicle;
import rs.ftn.sep.parking.repository.ParkingOrderRepository;
import rs.ftn.sep.parking.repository.UserRepository;
import rs.ftn.sep.parking.repository.VehicleRepository;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private static final Pattern PLATE = Pattern.compile("^[A-ZČĆŽŠĐ]{2}[ -]?[0-9]{3,5}[ -]?[A-ZČĆŽŠĐ]{1,2}$");

    private final VehicleRepository vehicles;
    private final UserRepository users;
    private final ParkingOrderRepository orders;

    public List<Vehicle> findAll(UUID userId) {
        return vehicles.findByOwnerIdAndActiveTrueOrderByPlate(userId);
    }

    public Vehicle get(UUID userId, UUID vehicleId) {
        return vehicles.findByIdAndOwnerIdAndActiveTrue(vehicleId, userId)
                .orElseThrow(() -> ApiException.notFound("Vozilo"));
    }

    public Vehicle add(UUID userId, String rawPlate) {
        String plate = rawPlate.trim().toUpperCase().replaceAll("\\s+", " ");
        if (!PLATE.matcher(plate).matches()) {
            throw ApiException.badRequest("INVALID_PLATE", "Registarska oznaka nije u ispravnom formatu (npr. NS 123-AB).");
        }
        if (vehicles.existsByOwnerIdAndPlateAndActiveTrue(userId, plate)) {
            throw ApiException.conflict("VEHICLE_EXISTS", "Vozilo sa ovom oznakom je već dodato.");
        }
        Vehicle vehicle = new Vehicle();
        vehicle.setOwner(users.getReferenceById(userId));
        vehicle.setPlate(plate);
        return vehicles.save(vehicle);
    }

    public void remove(UUID userId, UUID vehicleId) {
        Vehicle vehicle = get(userId, vehicleId);
        if (orders.existsByVehicleIdAndStatus(vehicleId, OrderStatus.PENDING)) {
            throw ApiException.conflict("PAYMENT_IN_PROGRESS", "Vozilo ima plaćanje u toku.");
        }
        vehicle.setActive(false);
        vehicles.save(vehicle);
    }
}
