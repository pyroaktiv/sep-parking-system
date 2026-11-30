package rs.ftn.sep.psp.client;

import java.time.Duration;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import rs.ftn.sep.psp.dto.PaymentStatusMessage;
import rs.ftn.sep.security.hmac.HmacClientInterceptor;

/** Potpisan webhook prema prodavcu, sa kratkim timeout-om (5.2, korak 3). */
@Component
public class WebhookClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final RestClient.Builder builder;

    public WebhookClient(RestClient.Builder builder, SslBundles sslBundles) {
        this.builder = builder.requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                .build(HttpClientSettings.ofSslBundle(sslBundles.getBundle("client"))
                        .withConnectTimeout(TIMEOUT)
                        .withReadTimeout(TIMEOUT)));
    }

    /** Baca izuzetak za svaki odgovor koji nije 2xx, pa se slanje ponavlja. */
    public void send(String url, String merchantCode, byte[] key, PaymentStatusMessage message) {
        builder.clone()
                .requestInterceptor(new HmacClientInterceptor(merchantCode, key))
                .build()
                .post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(message)
                .retrieve()
                .toBodilessEntity();
    }
}
