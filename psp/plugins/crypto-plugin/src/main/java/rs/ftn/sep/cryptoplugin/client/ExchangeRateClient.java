package rs.ftn.sep.cryptoplugin.client;

import java.math.BigDecimal;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.cryptoplugin.config.PluginProperties;
import rs.ftn.sep.cryptoplugin.exception.PluginException;

@Slf4j
@Component
public class ExchangeRateClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(4);

    private final PluginProperties props;
    private final RestClient rest;

    public ExchangeRateClient(PluginProperties props, RestClient.Builder builder) {
        this.props = props;
        this.rest = builder
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                        .build(HttpClientSettings.defaults().withTimeouts(TIMEOUT, TIMEOUT)))
                .build();
    }

    private record EthRate(Data data) {

        private record Data(BigDecimal amount) {
        }
    }

    public BigDecimal perEth(String currency) {
        EthRate rate;
        try {
            rate = rest.get().uri(props.ethRateUrl(), currency).retrieve().body(EthRate.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new PluginException(HttpStatus.UNPROCESSABLE_CONTENT, "UNSUPPORTED_CURRENCY");
        } catch (RestClientException e) {
            log.warn("Kurs nije dostupan: {}", e.getMessage());
            throw unavailable();
        }
        if (rate == null || rate.data() == null || rate.data().amount() == null || rate.data().amount().signum() <= 0) {
            throw unavailable();
        }
        return rate.data().amount();
    }

    private static PluginException unavailable() {
        return new PluginException(HttpStatus.SERVICE_UNAVAILABLE, "EXCHANGE_RATE_UNAVAILABLE");
    }
}
