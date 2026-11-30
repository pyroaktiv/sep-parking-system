package rs.ftn.sep.security.hmac;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.function.Function;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class HmacAuthenticationFilter extends OncePerRequestFilter {

    public static final String ROLE_API_CLIENT = "ROLE_API_CLIENT";

    private final String pathPrefix;
    private final Function<String, List<byte[]>> keysForClient;

    public HmacAuthenticationFilter(String pathPrefix, Function<String, byte[]> keyForClient) {
        this(keyForClient.andThen(key -> key == null ? List.<byte[]>of() : List.of(key)), pathPrefix);
    }

    private HmacAuthenticationFilter(Function<String, List<byte[]>> keysForClient, String pathPrefix) {
        this.pathPrefix = pathPrefix;
        this.keysForClient = keysForClient;
    }

    /**
     * Filter koji za jednog klijenta prihvata više važećih ključeva, npr. stari i novi API ključ
     * tokom rotacije (PCI DSS 8.6.3).
     */
    public static HmacAuthenticationFilter withKeys(String pathPrefix, Function<String, List<byte[]>> keysForClient) {
        return new HmacAuthenticationFilter(keysForClient, pathPrefix);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(pathPrefix);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        byte[] body = request.getInputStream().readAllBytes();
        String clientId = request.getHeader(Hmac.HEADER_CLIENT_ID);
        String path = request.getQueryString() == null
                ? request.getRequestURI()
                : request.getRequestURI() + "?" + request.getQueryString();

        String timestamp = request.getHeader(Hmac.HEADER_TIMESTAMP);
        String signature = request.getHeader(Hmac.HEADER_SIGNATURE);
        boolean valid = clientId != null && keysForClient.apply(clientId).stream()
                .anyMatch(key -> Hmac.verify(key, request.getMethod(), path, timestamp, body, signature));
        if (!valid) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        var auth = new UsernamePasswordAuthenticationToken(clientId, null, List.of(new SimpleGrantedAuthority(ROLE_API_CLIENT)));
        SecurityContextHolder.getContext().setAuthentication(auth);
        chain.doFilter(new CachedBodyRequest(request, body), response);
    }

    private static class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        CachedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream in = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                public int read() {
                    return in.read();
                }

                public boolean isFinished() {
                    return in.available() == 0;
                }

                public boolean isReady() {
                    return true;
                }

                public void setReadListener(ReadListener listener) {
                }
            };
        }
    }
}
