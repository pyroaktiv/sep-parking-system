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
import rs.ftn.sep.bank.config.BankProperties;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExchangeRateService {

    public static final String RSD = "RSD";
    public static final String UNSUPPORTED_CURRENCY = "UNSUPPORTED_CURRENCY";

    private final PublicApiClient publicApi;
    private final BankProperties props;
    private final Map<String, CachedRate> cache = new ConcurrentHashMap<>();

    private record CachedRate(BigDecimal buy, BigDecimal sell, Instant fetchedAt) {
    }

    public record Conversion(long amount, BigDecimal rate) {
    }

    public Conversion convert(long amount, String from, String to) {
        if (from.equals(to)) {
            return new Conversion(amount, null);
        }
        int fromDigits = fractionDigits(from);
        int toDigits = fractionDigits(to);
        BigDecimal rate = sell(from).divide(buy(to), MathContext.DECIMAL64).setScale(10, RoundingMode.HALF_UP);
        long converted = BigDecimal.valueOf(amount)
                .movePointLeft(fromDigits)
                .multiply(rate)
                .movePointRight(toDigits)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
        return new Conversion(converted, rate);
    }

    private BigDecimal sell(String currency) {
        return RSD.equals(currency) ? BigDecimal.ONE : rates(currency).sell();
    }

    private BigDecimal buy(String currency) {
        return RSD.equals(currency) ? BigDecimal.ONE : rates(currency).buy();
    }

    private static int fractionDigits(String currency) {
        try {
            return Math.max(0, Currency.getInstance(currency).getDefaultFractionDigits());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw unsupported();
        }
    }

    private CachedRate rates(String currency) {
        CachedRate cached = cache.get(currency);
        if (cached != null && cached.fetchedAt().plus(props.exchangeRateTtl()).isAfter(Instant.now())) {
            return cached;
        }
        try {
            PublicApiClient.Rate r = publicApi.rate(currency);
            if (r == null || !positive(r.exchangeBuy()) || !positive(r.exchangeSell())) {
                throw unsupported();
            }
            BigDecimal parity = BigDecimal.valueOf(r.parity() == null || r.parity() <= 0 ? 1 : r.parity());
            CachedRate fresh = new CachedRate(perUnit(r.exchangeBuy(), parity), perUnit(r.exchangeSell(), parity), Instant.now());
            cache.put(currency, fresh);
            return fresh;
        } catch (HttpClientErrorException.NotFound e) {
            throw unsupported();
        } catch (RestClientException e) {
            log.warn("Kursna lista nije dostupna: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "EXCHANGE_RATE_UNAVAILABLE");
        }
    }

    private static boolean positive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    private static BigDecimal perUnit(BigDecimal rsd, BigDecimal parity) {
        return rsd.divide(parity, MathContext.DECIMAL64).setScale(10, RoundingMode.HALF_UP);
    }

    private static ResponseStatusException unsupported() {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, UNSUPPORTED_CURRENCY);
    }
}
