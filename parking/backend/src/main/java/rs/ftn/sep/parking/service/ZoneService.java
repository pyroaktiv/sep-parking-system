package rs.ftn.sep.parking.service;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import rs.ftn.sep.parking.dto.QuoteResponse;
import rs.ftn.sep.parking.dto.ZoneRequest;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.Zone;
import rs.ftn.sep.parking.model.ZoneType;
import rs.ftn.sep.parking.repository.ZoneRepository;

@Service
@RequiredArgsConstructor
public class ZoneService {

    private static final ZoneId LOCAL_TIME = ZoneId.of("Europe/Belgrade");

    private final ZoneRepository zones;

    public List<Zone> findAll() {
        return zones.findByActiveTrueOrderByName();
    }

    public Zone get(UUID id) {
        return zones.findByIdAndActiveTrue(id).orElseThrow(() -> ApiException.notFound("Zona"));
    }

    public Zone create(ZoneRequest request) {
        Zone zone = new Zone();
        zone.setCurrency("RSD");
        return save(zone, request);
    }

    public Zone update(UUID id, ZoneRequest request) {
        return save(get(id), request);
    }

    public void deactivate(UUID id) {
        Zone zone = get(id);
        zone.setActive(false);
        zones.save(zone);
    }

    public boolean isBillingOpen(Zone zone) {
        LocalTime now = LocalTime.now(LOCAL_TIME);
        return !now.isBefore(zone.getBillingStart()) && now.isBefore(zone.getBillingEnd());
    }

    public QuoteResponse quote(Zone zone, int units) {
        if (units < 1 || units > zone.getMaxRegularUnits()) {
            throw ApiException.badRequest("INVALID_UNITS", "Broj jedinica mora biti između 1 i " + zone.getMaxRegularUnits() + ".");
        }
        return new QuoteResponse(units, units * zone.getRegularUnitMinutes(), units * zone.getRegularUnitPrice(),
                zone.getCurrency(), isBillingOpen(zone));
    }

    private Zone save(Zone zone, ZoneRequest request) {
        if (!request.billingStart().isBefore(request.billingEnd())) {
            throw ApiException.badRequest("INVALID_BILLING_HOURS", "Početak naplate mora biti pre kraja naplate.");
        }
        String address = request.address() == null || request.address().isBlank() ? null : request.address().trim();
        if (request.type() == ZoneType.LOCATION && address == null) {
            throw ApiException.badRequest("ADDRESS_REQUIRED", "Lokacija mora imati adresu.");
        }
        String code = request.code().toUpperCase();
        zones.findByCode(code).filter(other -> !other.getId().equals(zone.getId())).ifPresent(other -> {
            throw ApiException.conflict("ZONE_CODE_TAKEN", "Zona sa ovom šifrom već postoji.");
        });
        zone.setCode(code);
        zone.setName(request.name().trim());
        zone.setType(request.type());
        zone.setAddress(address);
        zone.setColor(request.color().toUpperCase());
        zone.setRegularUnitMinutes(request.regularUnitMinutes());
        zone.setRegularUnitPrice(request.regularUnitPrice());
        zone.setMaxRegularUnits(request.maxRegularUnits());
        zone.setExtendedUnitMinutes(request.extendedUnitMinutes());
        zone.setExtendedUnitPrice(request.extendedUnitPrice());
        zone.setMaxExtendedUnits(request.maxExtendedUnits());
        zone.setBillingStart(request.billingStart());
        zone.setBillingEnd(request.billingEnd());
        return zones.save(zone);
    }
}
