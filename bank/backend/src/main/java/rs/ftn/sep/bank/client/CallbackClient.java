package rs.ftn.sep.bank.client;

import java.time.Duration;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import rs.ftn.sep.bank.config.BankProperties;
import rs.ftn.sep.bank.dto.PaymentStatusResponse;
import rs.ftn.sep.bank.model.Partner;
import rs.ftn.sep.security.hmac.HmacClientInterceptor;

@Component
public class CallbackClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final BankProperties bank;
    private final RestClient.Builder builder;

    public CallbackClient(BankProperties bank, RestClient.Builder builder, SslBundles sslBundles) {
        this.bank = bank;
        this.builder = builder.requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                .build(HttpClientSettings.ofSslBundle(sslBundles.getBundle("client"))
                        .withTimeouts(CONNECT_TIMEOUT, READ_TIMEOUT)));
    }

    public void send(Partner partner, PaymentStatusResponse body) {
        builder.clone()
                .requestInterceptor(new HmacClientInterceptor(partner.getCode(), bank.partnerKeyBytes()))
                .build()
                .post()
                .uri(partner.getCallbackUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }
}
