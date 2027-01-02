package rs.ftn.sep.parking.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import rs.ftn.sep.parking.service.AuditService;
import rs.ftn.sep.security.hmac.HmacAuthenticationFilter;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final PspProperties psp;
    private final AuditService audit;
    private final AuditAccessDeniedHandler accessDeniedHandler;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        byte[] pspKey = psp.hmacKeyBytes();
        var pspSignatureFilter = new HmacAuthenticationFilter("/api/psp/",
                clientId -> clientId.equals(psp.merchantId()) ? pspKey : null)
                .onRejected(clientId -> audit.logFailure("API_CLIENT", clientId, "SIGNATURE_INVALID", null, null, null));

        http
            .addFilterBefore(pspSignatureFilter, AuthorizationFilter.class)
            .csrf(csrf -> csrf.spa().ignoringRequestMatchers("/api/psp/**"))
            .exceptionHandling(e -> e
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                .accessDeniedHandler(accessDeniedHandler))
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/error").permitAll()
                .requestMatchers("/api/auth/csrf", "/api/auth/register", "/api/auth/login").permitAll()
                .requestMatchers("/api/psp/**").hasAuthority(HmacAuthenticationFilter.ROLE_API_CLIENT)
                .requestMatchers("/api/auth/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/zones/**").hasAnyRole("DRIVER", "ADMIN")
                .requestMatchers("/api/zones/**").hasRole("ADMIN")
                .requestMatchers("/api/vehicles/**", "/api/orders/**", "/api/sessions/**").hasRole("DRIVER")
                .anyRequest().denyAll());
        return http.build();
    }
}
