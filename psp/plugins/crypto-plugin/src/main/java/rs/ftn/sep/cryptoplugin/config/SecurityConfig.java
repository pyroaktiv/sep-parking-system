package rs.ftn.sep.cryptoplugin.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import rs.ftn.sep.security.hmac.HmacAuthenticationFilter;

@Configuration
@EnableConfigurationProperties(PluginProperties.class)
public class SecurityConfig {

    private static final String CSP = "default-src 'self'; "
            + "style-src 'self' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; "
            + "frame-ancestors 'none'";

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, PluginProperties props) throws Exception {
        byte[] key = props.keyBytes();
        var signatureFilter = new HmacAuthenticationFilter("/crypto/",
                clientId -> PluginProperties.CRYPTO.equals(clientId) ? key : null);

        http
            .addFilterBefore(signatureFilter, AuthorizationFilter.class)
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h
                .contentSecurityPolicy(csp -> csp.policyDirectives(CSP))
                .referrerPolicy(r -> r.policy(ReferrerPolicy.NO_REFERRER)))
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/error").permitAll()
                .requestMatchers("/pay.html", "/pay.js", "/pay.css", "/logo.svg", "/api/payments/**").permitAll()
                .requestMatchers("/crypto/**").hasAuthority(HmacAuthenticationFilter.ROLE_API_CLIENT)
                .anyRequest().denyAll());
        return http.build();
    }
}
