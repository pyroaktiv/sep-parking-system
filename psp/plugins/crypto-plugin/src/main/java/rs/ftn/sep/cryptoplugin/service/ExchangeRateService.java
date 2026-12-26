package rs.ftn.sep.cryptoplugin.service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import rs.ftn.sep.cryptoplugin.client.ExchangeRateClient;
import rs.ftn.sep.cryptoplugin.exception.PluginException;

@Service
@RequiredArgsConstructor
public class ExchangeRateService {

    private static final int FIAT_DIGITS = 2;
    private static final int ETH_DIGITS = 18;
    private static final int RATE_SCALE = 10;

    private final ExchangeRateClient rates;

    public record Conversion(BigInteger wei, BigDecimal rate) {
    }

    public Conversion toWei(long amount, String currency) {
        BigDecimal currencyPerEth = switch (currency) {
            case "RSD" -> rates.eurPerEth().multiply(rates.rsdPerEur());
            case "EUR" -> rates.eurPerEth();
            default -> throw new PluginException(HttpStatus.UNPROCESSABLE_CONTENT, "UNSUPPORTED_CURRENCY");
        };
        BigDecimal rate = BigDecimal.ONE.divide(currencyPerEth, MathContext.DECIMAL64)
                .setScale(RATE_SCALE, RoundingMode.HALF_UP);
        BigInteger wei = BigDecimal.valueOf(amount)
                .movePointLeft(FIAT_DIGITS)
                .multiply(rate)
                .movePointRight(ETH_DIGITS)
                .toBigIntegerExact();
        return new Conversion(wei, rate);
    }
}
