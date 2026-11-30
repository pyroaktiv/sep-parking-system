package rs.ftn.sep.bankplugin.client;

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
import rs.ftn.sep.bankplugin.exception.PluginException;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.security.hmac.HmacClientInterceptor;

@Component
public class CoreClient {

    private static final Logger log = LoggerFactory.getLogger(CoreClient.class);

    private final PluginProperties props;
    private final RestClient.Builder builder;

    public CoreClient(PluginProperties props, RestClient.Builder builder, SslBundles sslBundles) {
        this.props = props;
        this.builder = builder
                .baseUrl(props.pspCoreUrl())
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                        .build(HttpClientSettings.ofSslBundle(sslBundles.getBundle("client"))));
    }

    public boolean report(String method, PluginResult result) {
        byte[] key = props.keyForMethod(method);
        if (key == null) {
            throw new PluginException(HttpStatus.BAD_REQUEST, "UNKNOWN_METHOD");
        }
        try {
            builder.clone()
                    .requestInterceptor(new HmacClientInterceptor(method, key))
                    .build()
                    .post()
                    .uri("/internal/results")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(result)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (HttpClientErrorException.NotFound e) {
            return false;
        } catch (RestClientException e) {
            log.warn("psp-core nije dostupan: {}", e.getMessage());
            throw new PluginException(HttpStatus.BAD_GATEWAY, "CORE_UNAVAILABLE");
        }
    }
}
