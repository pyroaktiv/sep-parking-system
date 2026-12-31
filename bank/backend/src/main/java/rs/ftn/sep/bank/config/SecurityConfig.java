package rs.ftn.sep.bank.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import rs.ftn.sep.bank.repository.PartnerRepository;
import rs.ftn.sep.bank.service.AuditService;
import rs.ftn.sep.security.hmac.HmacAuthenticationFilter;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final BankProperties bank;
    private final PartnerRepository partners;
    private final AuditService audit;
    private final AuditAccessDeniedHandler accessDeniedHandler;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        byte[] partnerKey = bank.partnerKeyBytes();
        var partnerSignatureFilter = new HmacAuthenticationFilter("/api/v1/",
                clientId -> partners.findByCode(clientId).filter(p -> p.isActive()).map(p -> partnerKey).orElse(null))
                .onRejected(clientId -> audit.log("PARTNER", clientId, "SIGNATURE_INVALID", null, null, "FAILURE", null));

        http
            .addFilterBefore(partnerSignatureFilter, AuthorizationFilter.class)
            .csrf(csrf -> csrf.ignoringRequestMatchers("/api/v1/**", "/api/pay/**"))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                .accessDeniedHandler(accessDeniedHandler))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/error").permitAll()
                .requestMatchers("/api/v1/**").hasAuthority(HmacAuthenticationFilter.ROLE_API_CLIENT)
                .requestMatchers("/api/pay/**").permitAll()
                .anyRequest().denyAll());
        return http.build();
    }
}
