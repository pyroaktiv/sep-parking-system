package rs.ftn.sep.bankplugin.client;

import java.time.Instant;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.bankplugin.config.PluginProperties;
import rs.ftn.sep.bankplugin.dto.BankCreateRequest;
import rs.ftn.sep.bankplugin.dto.BankCreated;
import rs.ftn.sep.bankplugin.dto.BankRefund;
import rs.ftn.sep.bankplugin.dto.BankStatus;
import rs.ftn.sep.bankplugin.exception.PluginException;
import rs.ftn.sep.security.hmac.HmacClientInterceptor;

@Component
public class BankClient {

    private static final Logger log = LoggerFactory.getLogger(BankClient.class);
    private static final String BASE = "/api/v1/payment-requests";

    private final RestClient rest;

    public BankClient(PluginProperties props, RestClient.Builder builder, SslBundles sslBundles) {
        this.rest = builder
                .baseUrl(props.bankUrl())
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                        .build(HttpClientSettings.ofSslBundle(sslBundles.getBundle("client"))))
                .requestInterceptor(new HmacClientInterceptor(props.bankPartnerCode(), props.bankPartnerKeyBytes()))
                .build();
    }

    public BankCreated create(BankCreateRequest request) {
        try {
            return rest.post()
                    .uri(BASE)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(BankCreated.class);
        } catch (HttpClientErrorException e) {
            log.warn("Banka je odbila zahtev: HTTP {} {}", e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new PluginException(HttpStatus.valueOf(422), "BANK_REJECTED");
        } catch (RestClientException e) {
            log.warn("Banka nije dostupna: {}", e.getMessage());
            throw new PluginException(HttpStatus.BAD_GATEWAY, "BANK_UNAVAILABLE");
        }
    }

    public Optional<BankStatus> statusById(String paymentId) {
        return get(() -> rest.get()
                .uri(BASE + "/{id}", paymentId)
                .retrieve()
                .body(BankStatus.class));
    }

    public Optional<BankStatus> statusByStan(String merchantId, String stan, Instant pspTimestamp) {
        return get(() -> rest.get()
                .uri(BASE + "?merchantId={m}&stan={s}&pspTimestamp={t}", merchantId, stan, pspTimestamp.toString())
                .retrieve()
                .body(BankStatus.class));
    }

    public Optional<BankRefund> refund(String paymentId) {
        try {
            return Optional.ofNullable(rest.post()
                    .uri(BASE + "/{id}/refund", paymentId)
                    .retrieve()
                    .body(BankRefund.class));
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.UnprocessableContent e) {
            log.warn("Banka je odbila povraćaj za {}: HTTP {}", paymentId, e.getStatusCode().value());
            return Optional.empty();
        } catch (RestClientException e) {
            log.warn("Banka nije dostupna: {}", e.getMessage());
            throw new PluginException(HttpStatus.BAD_GATEWAY, "BANK_UNAVAILABLE");
        }
    }

    private Optional<BankStatus> get(Supplier<BankStatus> call) {
        try {
            return Optional.ofNullable(call.get());
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            log.warn("Banka nije dostupna: {}", e.getMessage());
            throw new PluginException(HttpStatus.BAD_GATEWAY, "BANK_UNAVAILABLE");
        }
    }
}
