package rs.ftn.sep.bank.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.bank.dto.MobileLoginRequest;
import rs.ftn.sep.bank.dto.MobileUserResponse;
import rs.ftn.sep.bank.dto.QrPaymentResult;
import rs.ftn.sep.bank.dto.QrPreviewResponse;
import rs.ftn.sep.bank.dto.QrScanRequest;
import rs.ftn.sep.bank.model.BankUser;
import rs.ftn.sep.bank.service.MobileAuthService;
import rs.ftn.sep.bank.service.QrPaymentService;

/**
 * API mobilne aplikacije banke: prijava, računi, provera skeniranog QR koda i plaćanje. Sesija je na
 * serveru, a aplikacija je nosi u zaglavlju X-Auth-Token (O18).
 */
@RestController
@RequestMapping("/api/mobile")
@RequiredArgsConstructor
public class MobileController {

    private final MobileAuthService authService;
    private final QrPaymentService qrPayments;
    private final SecurityContextRepository securityContextRepository;

    @PostMapping("/login")
    public MobileUserResponse login(@Valid @RequestBody MobileLoginRequest request,
                                    HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        BankUser user = authService.login(request.username(), request.password());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                user.getId(), null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole()))));
        httpRequest.getSession(true);
        httpRequest.changeSessionId();
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        return MobileUserResponse.from(user, authService.accounts(user.getId()));
    }

    @GetMapping("/me")
    public MobileUserResponse me(@AuthenticationPrincipal UUID userId) {
        return MobileUserResponse.from(authService.get(userId), authService.accounts(userId));
    }

    @PostMapping("/qr/preview")
    public QrPreviewResponse preview(@Valid @RequestBody QrScanRequest request) {
        return qrPayments.preview(request);
    }

    @PostMapping("/qr/pay")
    public ResponseEntity<QrPaymentResult> pay(@AuthenticationPrincipal UUID userId, @Valid @RequestBody QrScanRequest request) {
        QrPaymentResult result = qrPayments.pay(userId, request);
        return ResponseEntity.status(result.failureReason() == null ? HttpStatus.OK : HttpStatus.UNPROCESSABLE_CONTENT)
                .body(result);
    }
}
