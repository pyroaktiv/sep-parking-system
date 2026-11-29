package rs.ftn.sep.parking.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.parking.dto.QuoteResponse;
import rs.ftn.sep.parking.dto.ZoneRequest;
import rs.ftn.sep.parking.dto.ZoneResponse;
import rs.ftn.sep.parking.model.Zone;
import rs.ftn.sep.parking.service.ZoneService;

@RestController
@RequestMapping("/api/zones")
@RequiredArgsConstructor
public class ZoneController {

    private final ZoneService zoneService;

    @GetMapping
    public List<ZoneResponse> findAll() {
        return zoneService.findAll().stream().map(this::toResponse).toList();
    }

    @GetMapping("/{id}/quote")
    public QuoteResponse quote(@PathVariable UUID id, @RequestParam int units) {
        return zoneService.quote(zoneService.get(id), units);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ZoneResponse create(@Valid @RequestBody ZoneRequest request) {
        return toResponse(zoneService.create(request));
    }

    @PutMapping("/{id}")
    public ZoneResponse update(@PathVariable UUID id, @Valid @RequestBody ZoneRequest request) {
        return toResponse(zoneService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        zoneService.deactivate(id);
    }

    private ZoneResponse toResponse(Zone zone) {
        return ZoneResponse.from(zone, zoneService.isBillingOpen(zone));
    }
}
