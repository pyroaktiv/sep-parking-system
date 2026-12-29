package rs.ftn.sep.paypalplugin.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import rs.ftn.sep.paypalplugin.client.ExchangeRateClient;
import rs.ftn.sep.paypalplugin.exception.PluginException;

/** Preračunavanje cene u EUR, jer PayPal ne podržava RSD. */
@Service
@RequiredArgsConstructor
public class ExchangeRateService {

    public static final String EUR = "EUR";
    public static final int EUR_DIGITS = 2;

    private static final String RSD = "RSD";
    private static final int RATE_SCALE = 10;

    private final ExchangeRateClient rates;

    /** Iznos u EUR i kurs (koliko evra vredi jedna jedinica valute cene); bez konverzije kurs je null. */
    public record Conversion(BigDecimal eur, BigDecimal rate) {
    }

    public Conversion toEur(long amount, String currency) {
        BigDecimal price = BigDecimal.valueOf(amount).movePointLeft(fractionDigits(currency));
        BigDecimal rate = null;
        if (!EUR.equals(currency)) {
            BigDecimal rsd = RSD.equals(currency) ? BigDecimal.ONE : rates.rsdPer(currency);
            rate = rsd.divide(rates.rsdPer(EUR), MathContext.DECIMAL64).setScale(RATE_SCALE, RoundingMode.HALF_UP);
            price = price.multiply(rate);
        }
        BigDecimal eur = price.setScale(EUR_DIGITS, RoundingMode.HALF_UP);
        if (eur.signum() <= 0) {
            throw new PluginException(HttpStatus.UNPROCESSABLE_CONTENT, "AMOUNT_TOO_SMALL");
        }
        return new Conversion(eur, rate);
    }

    private static int fractionDigits(String currency) {
        try {
            return Math.max(0, Currency.getInstance(currency).getDefaultFractionDigits());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new PluginException(HttpStatus.UNPROCESSABLE_CONTENT, "UNSUPPORTED_CURRENCY");
        }
    }
}
