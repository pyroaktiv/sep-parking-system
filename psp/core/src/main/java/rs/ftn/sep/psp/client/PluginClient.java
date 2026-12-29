package rs.ftn.sep.psp.client;

import java.time.Duration;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.plugin.api.PluginDescriptor;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.plugin.api.RefundResponse;
import rs.ftn.sep.plugin.api.StartPaymentResponse;
import rs.ftn.sep.security.hmac.HmacClientInterceptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pozivi plug-inova po ugovoru (ugovor-plugina.md). Svaki poziv je potpisan HMAC-om: X-Client-Id je
 * šifra plug-ina, a tajna njegov ključ (O12).
 */
@Slf4j
@Component
public class PluginClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_LOGO_BYTES = 100_000;

    private final RestClient.Builder builder;
    private final JsonMapper mapper;

    public PluginClient(RestClient.Builder builder, SslBundles sslBundles, JsonMapper mapper) {
        this.mapper = mapper;
        this.builder = builder.requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                .build(HttpClientSettings.ofSslBundle(sslBundles.getBundle("client"))
                        .withConnectTimeout(TIMEOUT)
                        .withReadTimeout(TIMEOUT)));
    }

    public PluginDescriptor descriptor(String baseUrl, String code, byte[] key) {
        return call(() -> client(code, key).get().uri(baseUrl + "/descriptor").retrieve().body(PluginDescriptor.class));
    }

    public StartPaymentResponse start(String baseUrl, String code, byte[] key, PluginTransaction tx) {
        return call(() -> client(code, key).post()
                .uri(baseUrl + "/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(tx)
                .retrieve()
                .body(StartPaymentResponse.class));
    }

    public PluginResult status(String baseUrl, String code, byte[] key, PluginTransaction tx) {
        JsonNode body = call(() -> client(code, key).post()
                .uri(baseUrl + "/payments/status")
                .contentType(MediaType.APPLICATION_JSON)
                .body(tx)
                .retrieve()
                .body(JsonNode.class));
        JsonNode result = body != null && body.isArray() ? body.get(0) : body;
        if (result == null || !result.isObject()) {
            throw new PluginCallException(false, "Neispravan odgovor na proveru statusa");
        }
        return mapper.treeToValue(result, PluginResult.class);
    }

    public RefundResponse refund(String baseUrl, String code, byte[] key, PluginTransaction tx) {
        return call(() -> client(code, key).post()
                .uri(baseUrl + "/payments/refund")
                .contentType(MediaType.APPLICATION_JSON)
                .body(tx)
                .retrieve()
                .body(RefundResponse.class));
    }

    /** Logo je javan (bez potpisa); preuzima se jednom i čuva u registru. */
    public ResponseEntity<byte[]> logo(String logoUrl) {
        ResponseEntity<byte[]> logo = call(() -> builder.clone().build().get().uri(logoUrl).retrieve().toEntity(byte[].class));
        if (logo.getBody() == null || logo.getBody().length > MAX_LOGO_BYTES) {
            throw new PluginCallException(true, "Logo nije ispravan");
        }
        return logo;
    }

    private RestClient client(String code, byte[] key) {
        return builder.clone().requestInterceptor(new HmacClientInterceptor(code, key)).build();
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (HttpClientErrorException e) {
            log.warn("Plug-in je odbio zahtev: HTTP {}", e.getStatusCode().value());
            throw new PluginCallException(true, "HTTP " + e.getStatusCode().value());
        } catch (RestClientException e) {
            log.warn("Plug-in nije dostupan: {}", e.getMessage());
            throw new PluginCallException(false, e.getMessage());
        }
    }
}
