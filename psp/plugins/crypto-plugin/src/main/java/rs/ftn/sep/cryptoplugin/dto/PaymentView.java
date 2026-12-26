package rs.ftn.sep.cryptoplugin.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigInteger;
import java.time.Instant;

public record PaymentView(
        String description,
        long amount,
        String currency,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigInteger wei,
        String walletAddress,
        String tag,
        Instant payUntil,
        String returnUrl) {
}
