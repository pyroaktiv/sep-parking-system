package rs.ftn.sep.parking.client;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import rs.ftn.sep.parking.config.PspProperties;
import rs.ftn.sep.parking.dto.PspInitRequest;
import rs.ftn.sep.parking.dto.PspInitResponse;
import rs.ftn.sep.parking.dto.PspPaymentStatus;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.security.hmac.HmacClientInterceptor;

@Component
public class PspClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final RestClient rest;

    public PspClient(PspProperties props, RestClient.Builder builder, SslBundles sslBundles) {
        this.rest = builder
                .baseUrl(props.baseUrl())
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                        .build(HttpClientSettings.ofSslBundle(sslBundles.getBundle("client"))
                                .withConnectTimeout(CONNECT_TIMEOUT)
                                .withReadTimeout(READ_TIMEOUT)))
                .requestInterceptor(new HmacClientInterceptor(props.merchantId(), props.hmacKeyBytes()))
                .build();
    }

    public PspInitResponse initPayment(ParkingOrder order, String description) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        var request = new PspInitRequest(order.getId(), now, order.getAmount(), order.getCurrency(), description,
                order.getExpiresAt());
        return rest.post()
                .uri("/api/v1/payments")
                .body(request)
                .retrieve()
                .body(PspInitResponse.class);
    }

    public PspPaymentStatus paymentStatus(UUID orderId) {
        return rest.get()
                .uri("/api/v1/payments/{id}", orderId)
                .retrieve()
                .body(PspPaymentStatus.class);
    }

    public void requestRefund(UUID orderId) {
        rest.post()
                .uri("/api/v1/payments/{id}/refund", orderId)
                .retrieve()
                .toBodilessEntity();
    }
}
