package rs.ftn.sep.paypalplugin.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.paypalplugin.config.PluginProperties;
import rs.ftn.sep.paypalplugin.exception.PluginException;

/** Srednji kurs NBS sa javnog API-ja: koliko dinara vredi jedna jedinica valute. */
@Slf4j
@Component
public class ExchangeRateClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private final PluginProperties props;
    private final RestClient rest;

    public ExchangeRateClient(PluginProperties props, RestClient.Builder builder) {
        this.props = props;
        this.rest = builder
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk()
                        .build(HttpClientSettings.defaults().withTimeouts(TIMEOUT, TIMEOUT)))
                .build();
    }

    private record Rate(@JsonProperty("exchange_middle") BigDecimal middle, Integer parity) {
    }

    public BigDecimal rsdPer(String currency) {
        Rate rate;
        try {
            rate = rest.get().uri(props.exchangeRateUrl(), currency.toLowerCase(Locale.ROOT)).retrieve().body(Rate.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new PluginException(HttpStatus.UNPROCESSABLE_CONTENT, "UNSUPPORTED_CURRENCY");
        } catch (RestClientException e) {
            log.warn("Kurs nije dostupan: {}", e.getMessage());
            throw unavailable();
        }
        if (rate == null || rate.middle() == null || rate.middle().signum() <= 0) {
            throw unavailable();
        }
        return rate.parity() == null ? rate.middle() : rate.middle().divide(BigDecimal.valueOf(rate.parity()));
    }

    private static PluginException unavailable() {
        return new PluginException(HttpStatus.SERVICE_UNAVAILABLE, "EXCHANGE_RATE_UNAVAILABLE");
    }
}
