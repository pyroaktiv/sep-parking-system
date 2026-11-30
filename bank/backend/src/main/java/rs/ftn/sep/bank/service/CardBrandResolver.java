package rs.ftn.sep.bank.service;

import java.util.Optional;
import rs.ftn.sep.bank.model.CardBrand;

public final class CardBrandResolver {

    private CardBrandResolver() {
    }

    public static Optional<CardBrand> resolve(String pan) {
        if (pan == null || pan.length() < 6) {
            return Optional.empty();
        }
        if (pan.startsWith("9891")) {
            return Optional.of(CardBrand.DINACARD);
        }
        if (pan.startsWith("4")) {
            return Optional.of(CardBrand.VISA);
        }
        int two = Integer.parseInt(pan.substring(0, 2));
        int four = Integer.parseInt(pan.substring(0, 4));
        if ((two >= 51 && two <= 55) || (four >= 2221 && four <= 2720)) {
            return Optional.of(CardBrand.MASTERCARD);
        }
        return Optional.empty();
    }
}
