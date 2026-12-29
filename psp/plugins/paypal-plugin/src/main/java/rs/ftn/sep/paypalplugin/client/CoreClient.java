package rs.ftn.sep.paypalplugin.client;

import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.paypalplugin.config.PluginProperties;
import rs.ftn.sep.paypalplugin.exception.PluginException;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.security.hmac.HmacClientInterceptor;

@Slf4j
@Component
public class CoreClient {

    private final RestClient rest;

    public CoreClient(PluginProperties props, RestClient.Builder builder, SslBundles sslBundles) {
        this.rest = builder
                .baseUrl(props.pspCoreUrl())
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                        .build(HttpClientSettings.ofSslBundle(sslBundles.getBundle("client"))))
                .requestInterceptor(new HmacClientInterceptor(PluginProperties.PAYPAL, props.keyBytes()))
                .build();
    }

    public PluginTransaction transaction(String externalId) {
        return call(() -> rest.get()
                .uri("/internal/transactions/{id}", externalId)
                .retrieve()
                .body(PluginTransaction.class));
    }

    public void report(PluginResult result) {
        call(() -> rest.post()
                .uri("/internal/results")
                .contentType(MediaType.APPLICATION_JSON)
                .body(result)
                .retrieve()
                .toBodilessEntity());
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (HttpClientErrorException.NotFound e) {
            throw new PluginException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        } catch (RestClientException e) {
            log.warn("psp-core nije dostupan: {}", e.getMessage());
            throw new PluginException(HttpStatus.SERVICE_UNAVAILABLE, "CORE_UNAVAILABLE");
        }
    }
}
