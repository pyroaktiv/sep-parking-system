package rs.ftn.sep.parking.service;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.parking.dto.QuoteResponse;
import rs.ftn.sep.parking.dto.ParkingAreaRequest;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.ParkingArea;
import rs.ftn.sep.parking.model.ParkingAreaType;
import rs.ftn.sep.parking.repository.ParkingAreaRepository;

@Service
@RequiredArgsConstructor
public class ParkingAreaService {

    private static final ZoneId LOCAL_TIME = ZoneId.of("Europe/Belgrade");

    private final ParkingAreaRepository parkingAreas;
    private final AuditService audit;

    public List<ParkingArea> findAll() {
        return parkingAreas.findByActiveTrueOrderByName();
    }

    public ParkingArea get(UUID id) {
        return parkingAreas.findByIdAndActiveTrue(id).orElseThrow(() -> ApiException.notFound("Zona"));
    }

    @Transactional
    public ParkingArea create(UUID adminId, ParkingAreaRequest request) {
        ParkingArea parkingArea = new ParkingArea();
        parkingArea.setCurrency("RSD");
        return save(parkingArea, request, adminId, "ZONE_CREATED");
    }

    @Transactional
    public ParkingArea update(UUID adminId, UUID id, ParkingAreaRequest request) {
        return save(get(id), request, adminId, "ZONE_UPDATED");
    }

    @Transactional
    public void deactivate(UUID adminId, UUID id) {
        ParkingArea parkingArea = get(id);
        parkingArea.setActive(false);
        logChange(adminId, "ZONE_DEACTIVATED", parkingArea);
    }

    public boolean isBillingOpen(ParkingArea parkingArea) {
        LocalTime now = LocalTime.now(LOCAL_TIME);
        return !now.isBefore(parkingArea.getBillingStart()) && now.isBefore(parkingArea.getBillingEnd());
    }

    public QuoteResponse quote(ParkingArea parkingArea, int units) {
        if (units < 1 || units > parkingArea.getMaxRegularUnits()) {
            throw ApiException.badRequest("INVALID_UNITS", "Broj jedinica mora biti između 1 i " + parkingArea.getMaxRegularUnits() + ".");
        }
        return new QuoteResponse(units, units * parkingArea.getRegularUnitMinutes(), units * parkingArea.getRegularUnitPrice(),
                parkingArea.getCurrency(), isBillingOpen(parkingArea));
    }

    private ParkingArea save(ParkingArea parkingArea, ParkingAreaRequest request, UUID adminId, String action) {
        if (!request.billingStart().isBefore(request.billingEnd())) {
            throw ApiException.badRequest("INVALID_BILLING_HOURS", "Početak naplate mora biti pre kraja naplate.");
        }
        String address = request.address() == null || request.address().isBlank() ? null : request.address().trim();
        if (request.type() == ParkingAreaType.LOCATION && address == null) {
            throw ApiException.badRequest("ADDRESS_REQUIRED", "Lokacija mora imati adresu.");
        }
        String code = request.code().toUpperCase();
        parkingAreas.findByCode(code).filter(other -> !other.getId().equals(parkingArea.getId())).ifPresent(other -> {
            throw ApiException.conflict("ZONE_CODE_TAKEN", "Zona sa ovom šifrom već postoji.");
        });
        parkingArea.setCode(code);
        parkingArea.setName(request.name().trim());
        parkingArea.setType(request.type());
        parkingArea.setAddress(address);
        parkingArea.setColor(request.color().toUpperCase());
        parkingArea.setRegularUnitMinutes(request.regularUnitMinutes());
        parkingArea.setRegularUnitPrice(request.regularUnitPrice());
        parkingArea.setMaxRegularUnits(request.maxRegularUnits());
        parkingArea.setExtendedUnitMinutes(request.extendedUnitMinutes());
        parkingArea.setExtendedUnitPrice(request.extendedUnitPrice());
        parkingArea.setMaxExtendedUnits(request.maxExtendedUnits());
        parkingArea.setBillingStart(request.billingStart());
        parkingArea.setBillingEnd(request.billingEnd());
        ParkingArea saved = parkingAreas.save(parkingArea);
        logChange(adminId, action, saved);
        return saved;
    }

    private void logChange(UUID adminId, String action, ParkingArea parkingArea) {
        audit.log("USER", adminId.toString(), action, "ZONE", parkingArea.getId().toString(),
                Map.of("code", parkingArea.getCode(),
                        "regularUnitPrice", parkingArea.getRegularUnitPrice(),
                        "extendedUnitPrice", parkingArea.getExtendedUnitPrice()));
    }
}
