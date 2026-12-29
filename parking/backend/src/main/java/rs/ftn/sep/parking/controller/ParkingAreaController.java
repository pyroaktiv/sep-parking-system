package rs.ftn.sep.parking.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
import rs.ftn.sep.parking.dto.ParkingAreaRequest;
import rs.ftn.sep.parking.dto.ParkingAreaResponse;
import rs.ftn.sep.parking.model.ParkingArea;
import rs.ftn.sep.parking.service.ParkingAreaService;

@RestController
@RequestMapping("/api/zones")
@RequiredArgsConstructor
public class ParkingAreaController {

    private final ParkingAreaService parkingAreaService;

    @GetMapping
    public List<ParkingAreaResponse> findAll() {
        return parkingAreaService.findAll().stream().map(this::toResponse).toList();
    }

    @GetMapping("/{id}/quote")
    public QuoteResponse quote(@PathVariable UUID id, @RequestParam int units) {
        return parkingAreaService.quote(parkingAreaService.get(id), units);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParkingAreaResponse create(@AuthenticationPrincipal UUID adminId,
                                      @Valid @RequestBody ParkingAreaRequest request) {
        return toResponse(parkingAreaService.create(adminId, request));
    }

    @PutMapping("/{id}")
    public ParkingAreaResponse update(@AuthenticationPrincipal UUID adminId, @PathVariable UUID id,
                                      @Valid @RequestBody ParkingAreaRequest request) {
        return toResponse(parkingAreaService.update(adminId, id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UUID adminId, @PathVariable UUID id) {
        parkingAreaService.deactivate(adminId, id);
    }

    private ParkingAreaResponse toResponse(ParkingArea parkingArea) {
        return ParkingAreaResponse.from(parkingArea, parkingAreaService.isBillingOpen(parkingArea));
    }
}
