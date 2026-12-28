package rs.ftn.sep.psp.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import rs.ftn.sep.psp.service.AuditService;
import rs.ftn.sep.psp.service.KeyService;
import rs.ftn.sep.security.hmac.HmacAuthenticationFilter;

/**
 * Tri vrste pristupa (PCI DSS 7): prodavci i plug-inovi potpisuju zahteve HMAC-om (O12), osoblje se
 * prijavljuje serverskom sesijom (O18), a checkout je javan i zaštićen slučajnim UUID-om u linku.
 * Sve što nije izričito dozvoljeno je zabranjeno (7.3.3).
 */
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    public static final String PASSWORD_CHANGE_REQUIRED = "PASSWORD_CHANGE_REQUIRED";
    public static final String MFA_SETUP_REQUIRED = "MFA_SETUP_REQUIRED";

    private final KeyService keys;
    private final AuditService audit;
    private final AuditAccessDeniedHandler accessDeniedHandler;

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        // X-Client-Id je MERCHANT_ID prodavca, odnosno šifra plug-ina; svaki prefiks ima svoj izvor ključeva.
        var merchantSignature = HmacAuthenticationFilter.withKeys("/api/v1/", keys::merchantKeys)
                .onRejected(clientId -> signatureInvalid("API_CLIENT", clientId));
        var pluginSignature = HmacAuthenticationFilter.withKeys("/internal/", keys::pluginKeys)
                .onRejected(clientId -> signatureInvalid("PLUGIN", clientId));

        http
            .addFilterBefore(merchantSignature, AuthorizationFilter.class)
            .addFilterBefore(pluginSignature, AuthorizationFilter.class)
            .csrf(csrf -> csrf.spa().ignoringRequestMatchers("/api/v1/**", "/internal/**", "/api/checkout/**"))
            .requestCache(cache -> cache.disable())
            .exceptionHandling(e -> e
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                .accessDeniedHandler(accessDeniedHandler))
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/error").permitAll()
                .requestMatchers("/api/auth/csrf", "/api/auth/login").permitAll()
                .requestMatchers("/api/checkout/**").permitAll()
                .requestMatchers("/api/v1/**", "/internal/**").hasAuthority(HmacAuthenticationFilter.ROLE_API_CLIENT)
                .requestMatchers("/api/auth/mfa/**").hasAuthority(MFA_SETUP_REQUIRED)
                .requestMatchers("/api/auth/**").authenticated()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/client/**").hasRole("CLIENT")
                .anyRequest().denyAll());
        return http.build();
    }

    private void signatureInvalid(String actorType, String clientId) {
        audit.logFailure(actorType, clientId, "SIGNATURE_INVALID", null, null, null);
    }
}
