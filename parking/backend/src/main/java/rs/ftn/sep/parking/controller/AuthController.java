package rs.ftn.sep.parking.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.parking.dto.ChangePasswordRequest;
import rs.ftn.sep.parking.dto.LoginRequest;
import rs.ftn.sep.parking.dto.RegisterRequest;
import rs.ftn.sep.parking.dto.UserResponse;
import rs.ftn.sep.parking.model.AppUser;
import rs.ftn.sep.parking.service.AuthService;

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

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return UserResponse.from(authService.register(request));
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest request,
                              HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        AppUser user = authService.login(request.email(), request.password());
        startSession(user, httpRequest, httpResponse);
        return UserResponse.from(user);
    }

    @PostMapping("/password")
    public UserResponse changePassword(@AuthenticationPrincipal UUID userId,
                                       @Valid @RequestBody ChangePasswordRequest request,
                                       HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        AppUser user = authService.changePassword(userId, request);
        startSession(user, httpRequest, httpResponse);
        return UserResponse.from(user);
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal UUID userId) {
        return UserResponse.from(authService.get(userId));
    }

    private void startSession(AppUser user, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String authority = user.isMustChangePassword() ? "PASSWORD_CHANGE_REQUIRED" : "ROLE_" + user.getRole();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                user.getId(), null, List.of(new SimpleGrantedAuthority(authority))));
        httpRequest.getSession(true);
        httpRequest.changeSessionId();
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
    }
}
