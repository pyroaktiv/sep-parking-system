package rs.ftn.sep.bankplugin.config;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import rs.ftn.sep.security.hmac.HmacAuthenticationFilter;

@Configuration
@EnableConfigurationProperties(PluginProperties.class)
public class SecurityConfig {

    private static final String LOGO = "/card/logo.svg";
    private static final String QR_LOGO = "/qr/logo.svg";

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, PluginProperties props) throws Exception {
        Map<String, byte[]> keys = new HashMap<>();
        putIfPresent(keys, PluginProperties.CARD, props.keyForMethod(PluginProperties.CARD));
        putIfPresent(keys, PluginProperties.QR, props.keyForMethod(PluginProperties.QR));
        putIfPresent(keys, props.bankPartnerCode(), props.bankPartnerKeyBytes());

        var signatureFilter = new HmacAuthenticationFilter("/", keys::get) {
            @Override
            protected boolean shouldNotFilter(HttpServletRequest request) {
                String uri = request.getRequestURI();
                return uri.startsWith("/actuator/") || uri.equals("/error") || uri.equals(LOGO) || uri.equals(QR_LOGO);
            }
        };

        http
            .addFilterBefore(signatureFilter, AuthorizationFilter.class)
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/error", LOGO, QR_LOGO).permitAll()
                .requestMatchers("/card/**", "/qr/**", "/callback").hasAuthority(HmacAuthenticationFilter.ROLE_API_CLIENT)
                .anyRequest().denyAll());
        return http.build();
    }

    private static void putIfPresent(Map<String, byte[]> keys, String clientId, byte[] key) {
        if (clientId != null && key != null) {
            keys.put(clientId, key);
        }
    }
}
