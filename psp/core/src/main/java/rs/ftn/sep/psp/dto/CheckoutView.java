package rs.ftn.sep.psp.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Podaci za checkout stranicu. Kada je izbor napravljen, redirectUrl je adresa izabranog načina
 * plaćanja; kada je transakcija završena, merchantUrl je adresa prodavca na koju se kupac vraća.
 */
public record CheckoutView(
        UUID transactionId,
        String merchantName,
        String description,
        long amount,
        String currency,
        Instant expiresAt,
        String status,
        String selectedMethod,
        String redirectUrl,
        String merchantUrl,
        List<Method> methods) {

    public record Method(String code, String name, boolean hasLogo) {
    }
}
