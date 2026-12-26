package rs.ftn.sep.cryptoplugin.service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import rs.ftn.sep.cryptoplugin.client.ExchangeRateClient;
import rs.ftn.sep.cryptoplugin.exception.PluginException;

@Service
@RequiredArgsConstructor
public class ExchangeRateService {

    private static final int ETH_DIGITS = 18;
    private static final int RATE_SCALE = 10;

    private final ExchangeRateClient rates;

    public record Conversion(BigInteger wei, BigDecimal rate) {
    }

    public Conversion toWei(long amount, String currency) {
        int fiatDigits = fractionDigits(currency);
        BigDecimal rate = BigDecimal.ONE.divide(rates.perEth(currency), MathContext.DECIMAL64)
                .setScale(RATE_SCALE, RoundingMode.HALF_UP);
        BigInteger wei = BigDecimal.valueOf(amount)
                .movePointLeft(fiatDigits)
                .multiply(rate)
                .movePointRight(ETH_DIGITS)
                .toBigIntegerExact();
        return new Conversion(wei, rate);
    }

    private static int fractionDigits(String currency) {
        try {
            return Math.max(0, Currency.getInstance(currency).getDefaultFractionDigits());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new PluginException(HttpStatus.UNPROCESSABLE_CONTENT, "UNSUPPORTED_CURRENCY");
        }
    }
}
