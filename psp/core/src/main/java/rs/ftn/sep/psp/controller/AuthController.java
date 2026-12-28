package rs.ftn.sep.psp.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.psp.config.SecurityConfig;
import rs.ftn.sep.psp.dto.PortalDtos.ChangePasswordRequest;
import rs.ftn.sep.psp.dto.PortalDtos.LoginRequest;
import rs.ftn.sep.psp.dto.PortalDtos.MfaCodeRequest;
import rs.ftn.sep.psp.dto.PortalDtos.MfaSetupResponse;
import rs.ftn.sep.psp.dto.PortalDtos.UserResponse;
import rs.ftn.sep.psp.model.PspUser;
import rs.ftn.sep.psp.service.AuthService;

/**
 * Prijava na portal serverskom sesijom (O18). Dok korisnik ne promeni početnu lozinku (PCI DSS 8.3.5) i
 * ne podesi MFA (8.4), sesija nosi samo pravo na taj korak.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SecurityContextRepository securityContextRepository;

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName());
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        PspUser user = authService.login(request.username(), request.password(), request.code());
        startSession(user, httpRequest, httpResponse);
        return UserResponse.from(user);
    }

    @PostMapping("/password")
    public UserResponse changePassword(@AuthenticationPrincipal UUID userId, @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        PspUser user = authService.changePassword(userId, request);
        startSession(user, httpRequest, httpResponse);
        return UserResponse.from(user);
    }

    @PostMapping("/mfa/setup")
    public MfaSetupResponse startMfaSetup(@AuthenticationPrincipal UUID userId) {
        return authService.startMfaSetup(userId);
    }

    @PostMapping("/mfa/confirm")
    public UserResponse confirmMfaSetup(@AuthenticationPrincipal UUID userId, @Valid @RequestBody MfaCodeRequest request,
            HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        PspUser user = authService.confirmMfaSetup(userId, request.code());
        startSession(user, httpRequest, httpResponse);
        return UserResponse.from(user);
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal UUID userId) {
        return UserResponse.from(authService.get(userId));
    }

    private void startSession(PspUser user, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String authority = user.isMustChangePassword() ? SecurityConfig.PASSWORD_CHANGE_REQUIRED
                : !user.isMfaEnabled() ? SecurityConfig.MFA_SETUP_REQUIRED
                : "ROLE_" + user.getRole();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                user.getId(), null, List.of(new SimpleGrantedAuthority(authority))));
        httpRequest.getSession(true);
        httpRequest.changeSessionId();
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
    }
}
