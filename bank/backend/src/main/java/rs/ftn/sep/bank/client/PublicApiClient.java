package rs.ftn.sep.bank.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import rs.ftn.sep.bank.config.BankProperties;
import rs.ftn.sep.bank.config.QrProperties;

@Component
public class PublicApiClient {

    private final BankProperties bank;
    private final QrProperties props;
    private final RestClient rest;

    public PublicApiClient(BankProperties bank, QrProperties props, RestClient.Builder builder) {
        this.bank = bank;
        this.props = props;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.rest = builder.clone().requestFactory(factory).build();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Rate(
            String code,
            @JsonProperty("exchange_buy") BigDecimal exchangeBuy,
            @JsonProperty("exchange_sell") BigDecimal exchangeSell,
            Integer parity) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record NbsResult(Status s, List<String> e) {

        @JsonIgnoreProperties(ignoreUnknown = true)
        public record Status(int code, String desc) {
        }
    }

    public Rate rate(String currency) {
        return rest.get()
                .uri(bank.exchangeRateUrl(), currency.toLowerCase(Locale.ROOT))
                .retrieve()
                .body(Rate.class);
    }

    public NbsResult validateOnNbs(String payload) {
        return rest.post()
                .uri(props.nbsValidatorUrl())
                .contentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8))
                .body(payload)
                .retrieve()
                .body(NbsResult.class);
    }
}
