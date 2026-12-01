package rs.ftn.sep.psp.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.psp.dto.PortalDtos.ActiveRequest;
import rs.ftn.sep.psp.dto.PortalDtos.ApiKeyResponse;
import rs.ftn.sep.psp.dto.PortalDtos.MerchantResponse;
import rs.ftn.sep.psp.dto.PortalDtos.MerchantUrlsRequest;
import rs.ftn.sep.psp.dto.PortalDtos.TransactionResponse;
import rs.ftn.sep.psp.service.AuthService;
import rs.ftn.sep.psp.service.PortalService;

/** Klijentski portal (3.6): korisnik klijenta vidi i menja samo prodavce svog klijenta. */
@RestController
@RequestMapping("/api/client")
@RequiredArgsConstructor
public class ClientPortalController {

    private final PortalService portal;
    private final AuthService authService;

    @GetMapping("/merchants")
    public List<MerchantResponse> merchants(@AuthenticationPrincipal UUID userId) {
        return portal.merchants(clientOf(userId));
    }

    @PutMapping("/merchants/{merchantId}/urls")
    public MerchantResponse updateUrls(@AuthenticationPrincipal UUID userId, @PathVariable UUID merchantId,
            @Valid @RequestBody MerchantUrlsRequest request) {
        return portal.updateUrls(merchantId, clientOf(userId), request, userId.toString());
    }

    @PostMapping("/merchants/{merchantId}/api-key")
    public ApiKeyResponse rotateKey(@AuthenticationPrincipal UUID userId, @PathVariable UUID merchantId) {
        return portal.rotateKey(merchantId, clientOf(userId), userId.toString());
    }

    @PutMapping("/merchants/{merchantId}/subscriptions/{code}/active")
    public MerchantResponse setSubscriptionActive(@AuthenticationPrincipal UUID userId, @PathVariable UUID merchantId,
            @PathVariable String code, @RequestBody ActiveRequest request) {
        return portal.setSubscriptionActive(merchantId, clientOf(userId), code, request.active(), userId.toString());
    }

    @GetMapping("/transactions")
    public List<TransactionResponse> transactions(@AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) UUID merchantId) {
        return portal.transactions(clientOf(userId), merchantId);
    }

    private UUID clientOf(UUID userId) {
        return authService.get(userId).getClient().getId();
    }
}
