package rs.ftn.sep.psp.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import rs.ftn.sep.psp.service.AuditService;

/** Zahtev bez dozvole (403) ostavlja trag u audit logu (PCI DSS 10.2.1.4). */
@Component
@RequiredArgsConstructor
public class AuditAccessDeniedHandler implements AccessDeniedHandler {

    private final AuditService audit;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        Authentication user = SecurityContextHolder.getContext().getAuthentication();
        audit.logFailure("USER", user == null ? null : user.getName(), "ACCESS_DENIED", null, null,
                Map.of("method", request.getMethod(), "path", request.getRequestURI()));
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
    }
}
