package rs.ftn.sep.bank.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Currency;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import rs.ftn.sep.bank.client.PublicApiClient;
import rs.ftn.sep.bank.config.QrProperties;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExchangeRateService {

    public static final String RSD = "RSD";

    private final PublicApiClient publicApi;
    private final QrProperties props;
    private final Map<String, CachedRate> cache = new ConcurrentHashMap<>();

    private record CachedRate(BigDecimal rsdPerUnit, Instant fetchedAt) {
    }

    public record Conversion(long amountRsd, BigDecimal rate) {
    }

    public Conversion toRsd(long amount, String currency) {
        if (RSD.equals(currency)) {
            return new Conversion(amount, null);
        }
        int fractionDigits;
        try {
            fractionDigits = Math.max(0, Currency.getInstance(currency).getDefaultFractionDigits());
        } catch (IllegalArgumentException e) {
            throw unsupported();
        }
        BigDecimal rate = rate(currency);
        long rsd = BigDecimal.valueOf(amount)
                .movePointLeft(fractionDigits)
                .multiply(rate)
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
        return new Conversion(rsd, rate);
    }

    private BigDecimal rate(String currency) {
        CachedRate cached = cache.get(currency);
        if (cached != null && cached.fetchedAt().plus(props.exchangeRateTtl()).isAfter(Instant.now())) {
            return cached.rsdPerUnit();
        }
        try {
            PublicApiClient.Rate r = publicApi.rate(currency);
            if (r == null || r.exchangeSell() == null || r.exchangeSell().signum() <= 0) {
                throw unsupported();
            }
            int parity = r.parity() == null || r.parity() <= 0 ? 1 : r.parity();
            BigDecimal rsdPerUnit = r.exchangeSell().divide(BigDecimal.valueOf(parity), MathContext.DECIMAL64)
                    .setScale(10, RoundingMode.HALF_UP);
            cache.put(currency, new CachedRate(rsdPerUnit, Instant.now()));
            return rsdPerUnit;
        } catch (HttpClientErrorException.NotFound e) {
            throw unsupported();
        } catch (RestClientException e) {
            log.warn("Kursna lista nije dostupna: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "EXCHANGE_RATE_UNAVAILABLE");
        }
    }

    private static ResponseStatusException unsupported() {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "UNSUPPORTED_CURRENCY");
    }
}
