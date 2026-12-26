package rs.ftn.sep.cryptoplugin.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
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

    private record EurRate(@JsonProperty("exchange_middle") BigDecimal middle) {
    }

    private record EthRate(Data data) {

        private record Data(BigDecimal amount) {
        }
    }

    public BigDecimal rsdPerEur() {
        EurRate rate = get(props.eurRateUrl(), EurRate.class);
        return positive(rate == null ? null : rate.middle());
    }

    public BigDecimal eurPerEth() {
        EthRate rate = get(props.ethRateUrl(), EthRate.class);
        return positive(rate == null || rate.data() == null ? null : rate.data().amount());
    }

    private <T> T get(String url, Class<T> type) {
        try {
            return rest.get().uri(url).retrieve().body(type);
        } catch (RestClientException e) {
            log.warn("Kurs nije dostupan: {}", e.getMessage());
            throw unavailable();
        }
    }

    private static BigDecimal positive(BigDecimal rate) {
        if (rate == null || rate.signum() <= 0) {
            throw unavailable();
        }
        return rate;
    }

    private static PluginException unavailable() {
        return new PluginException(HttpStatus.SERVICE_UNAVAILABLE, "EXCHANGE_RATE_UNAVAILABLE");
    }
}
