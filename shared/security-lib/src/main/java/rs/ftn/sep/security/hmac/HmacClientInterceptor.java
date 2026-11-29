package rs.ftn.sep.security.hmac;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

public class HmacClientInterceptor implements ClientHttpRequestInterceptor {

    private final String clientId;
    private final byte[] key;

    public HmacClientInterceptor(String clientId, byte[] key) {
        this.clientId = clientId;
        this.key = key;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        String timestamp = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        request.getHeaders().set(Hmac.HEADER_CLIENT_ID, clientId);
        request.getHeaders().set(Hmac.HEADER_TIMESTAMP, timestamp);
        request.getHeaders().set(Hmac.HEADER_SIGNATURE,
                Hmac.sign(key, request.getMethod().name(), pathWithQuery(request.getURI()), timestamp, body));
        return execution.execute(request, body);
    }

    private static String pathWithQuery(URI uri) {
        return uri.getRawQuery() == null ? uri.getRawPath() : uri.getRawPath() + "?" + uri.getRawQuery();
    }
}
