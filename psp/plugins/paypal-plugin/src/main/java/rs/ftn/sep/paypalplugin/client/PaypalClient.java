package rs.ftn.sep.paypalplugin.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.paypalplugin.config.PluginProperties;
import rs.ftn.sep.paypalplugin.dto.PaypalOrder;
import rs.ftn.sep.paypalplugin.exception.PluginException;

/**
 * PayPal REST API (Orders v2 i Payments v2). Svaki POST nosi PayPal-Request-Id, pa ponovljen poziv vraća
 * ishod prvog. Odbijen zahtev (4xx) je {@link PluginException} sa statusom 422 i PayPal šifrom greške, a
 * nedostupnost, i neispravni pristupni podaci, sa statusom 503: tada ishod nije poznat i poziv se ponavlja.
 */
@Slf4j
@Component
public class PaypalClient {

    /** Dva poziva (token i sam zahtev) moraju da stanu u 10 s, koliko psp-core čeka plug-in. */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(6);
    private static final Duration TOKEN_MARGIN = Duration.ofMinutes(1);

    private final PluginProperties props;
    private final RestClient rest;
    private volatile Token token;

    public PaypalClient(PluginProperties props, RestClient.Builder builder) {
        this.props = props;
        this.rest = builder
                .baseUrl(props.paypalUrl())
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                        .build(HttpClientSettings.defaults().withTimeouts(CONNECT_TIMEOUT, READ_TIMEOUT)))
                // Telo se šalje sa Content-Length, a ne u delovima (chunked).
                .bufferContent((uri, method) -> true)
                .build();
    }

    private record Token(String value, Instant validUntil) {
    }

    private record TokenResponse(@JsonProperty("access_token") String accessToken, @JsonProperty("expires_in") long expiresIn) {
    }

    private record ErrorResponse(String name, List<Detail> details) {

        private record Detail(String issue) {
        }

        private String code() {
            return details == null || details.isEmpty() || details.getFirst().issue() == null ? name
                    : details.getFirst().issue();
        }
    }

    public PaypalOrder createOrder(String requestId, Map<String, Object> order) {
        return post("/v2/checkout/orders", requestId, order, PaypalOrder.class);
    }

    public Optional<PaypalOrder> order(String orderId) {
        try {
            return Optional.of(call(() -> rest.get()
                    .uri("/v2/checkout/orders/{id}", orderId)
                    .headers(h -> h.setBearerAuth(token()))
                    .retrieve()
                    .body(PaypalOrder.class)));
        } catch (PluginException e) {
            if (e.getStatus() == HttpStatus.NOT_FOUND) {
                return Optional.empty();
            }
            throw e;
        }
    }

    public PaypalOrder captureOrder(String requestId, String orderId) {
        return post("/v2/checkout/orders/" + orderId + "/capture", requestId, Map.of(), PaypalOrder.class);
    }

    /** Povraćaj cele naplate: telo bez iznosa. */
    public PaypalOrder.Refund refundCapture(String requestId, String captureId) {
        return post("/v2/payments/captures/" + captureId + "/refund", requestId, Map.of(), PaypalOrder.Refund.class);
    }

    private <T> T post(String path, String requestId, Object body, Class<T> type) {
        return call(() -> rest.post()
                .uri(path)
                .headers(h -> h.setBearerAuth(token()))
                .header("PayPal-Request-Id", requestId)
                .header("Prefer", "return=representation")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(type));
    }

    private String token() {
        Token current = token;
        if (current == null || !current.validUntil().isAfter(Instant.now())) {
            TokenResponse response = rest.post()
                    .uri("/v1/oauth2/token")
                    .headers(h -> h.setBasicAuth(props.clientId().trim(), props.clientSecret().trim()))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body("grant_type=client_credentials")
                    .retrieve()
                    .body(TokenResponse.class);
            current = new Token(response.accessToken(),
                    Instant.now().plusSeconds(response.expiresIn()).minus(TOKEN_MARGIN));
            token = current;
        }
        return current.value();
    }

    private <T> T call(Supplier<T> request) {
        try {
            T response = request.get();
            if (response == null) {
                throw unavailable("prazan odgovor");
            }
            return response;
        } catch (HttpClientErrorException.NotFound e) {
            throw new PluginException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        } catch (HttpClientErrorException.BadRequest | HttpClientErrorException.UnprocessableContent e) {
            String code = errorCode(e);
            log.warn("PayPal je odbio zahtev: {}", code);
            throw new PluginException(HttpStatus.UNPROCESSABLE_CONTENT, code);
        } catch (HttpClientErrorException.Unauthorized e) {
            token = null;
            throw unavailable("pristupni podaci ili token nisu prihvaćeni");
        } catch (RestClientException e) {
            throw unavailable(e.getMessage());
        }
    }

    private static String errorCode(HttpClientErrorException e) {
        try {
            ErrorResponse error = e.getResponseBodyAs(ErrorResponse.class);
            return error == null || error.code() == null ? "PAYPAL_REJECTED" : error.code();
        } catch (RestClientException unreadable) {
            return "PAYPAL_REJECTED";
        }
    }

    private static PluginException unavailable(String reason) {
        log.warn("PayPal nije dostupan: {}", reason);
        return new PluginException(HttpStatus.SERVICE_UNAVAILABLE, "PAYPAL_UNAVAILABLE");
    }
}
