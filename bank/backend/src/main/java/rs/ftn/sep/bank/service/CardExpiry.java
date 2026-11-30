package rs.ftn.sep.bank.service;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CardExpiry {

    private static final Pattern FORMAT = Pattern.compile("^(0[1-9]|1[0-2])/(\\d{2})$");
    private static final ZoneId ZONE = ZoneId.of("Europe/Belgrade");

    private CardExpiry() {
    }

    public static Optional<YearMonth> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        Matcher m = FORMAT.matcher(value.trim());
        if (!m.matches()) {
            return Optional.empty();
        }
        return Optional.of(YearMonth.of(2000 + Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1))));
    }

    public static boolean isExpired(YearMonth expiry) {
        return expiry.isBefore(YearMonth.now(ZONE));
    }
}
