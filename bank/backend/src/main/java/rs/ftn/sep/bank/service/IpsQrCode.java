package rs.ftn.sep.bank.service;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class IpsQrCode {

    private static final List<String> TAG_ORDER = List.of("K", "V", "C", "R", "N", "I", "P", "SF", "S", "M", "JS", "RO", "RL", "RP");

    private static final Pattern ACCOUNT = Pattern.compile("\\d{18}");
    private static final Pattern AMOUNT = Pattern.compile("RSD(\\d{1,15}),(\\d{0,2})");
    private static final Pattern PAYMENT_CODE = Pattern.compile("[12]\\d{2}");
    private static final Pattern REFERENCE = Pattern.compile("(\\d{2})(.{1,23})");

    private static final int MAX_NAME = 70;
    private static final int MAX_PURPOSE = 35;

    private IpsQrCode() {
    }

    public record Data(String account, String name, long amountRsd, String paymentCode, String purpose, String reference) {
    }

    public static String format(Data d) {
        StringBuilder sb = new StringBuilder()
                .append("K:PR|V:01|C:1")
                .append("|R:").append(d.account())
                .append("|N:").append(clean(d.name(), MAX_NAME))
                .append("|I:RSD").append(d.amountRsd() / 100).append(',').append(String.format("%02d", d.amountRsd() % 100))
                .append("|SF:").append(d.paymentCode());
        if (d.purpose() != null && !d.purpose().isBlank()) {
            sb.append("|S:").append(clean(d.purpose(), MAX_PURPOSE));
        }
        if (d.reference() != null) {
            sb.append("|RO:").append(d.reference());
        }
        String payload = sb.toString();

        return parse(payload).map(x -> payload).orElseThrow(() -> new IllegalStateException("Neispravan IPS QR kod"));
    }

    public static Optional<Data> parse(String payload) {
        if (payload == null || payload.isBlank() || payload.length() > 1000) {
            return Optional.empty();
        }
        Map<String, String> tags = new LinkedHashMap<>();
        int lastIndex = -1;
        for (String part : payload.strip().split("\\|", -1)) {
            int colon = part.indexOf(':');
            if (colon <= 0) {
                return Optional.empty();
            }
            String tag = part.substring(0, colon);
            int index = TAG_ORDER.indexOf(tag);
            if (index <= lastIndex) {
                return Optional.empty();
            }
            lastIndex = index;
            tags.put(tag, part.substring(colon + 1));
        }

        if (!"PR".equals(tags.get("K")) || !"01".equals(tags.get("V")) || !"1".equals(tags.get("C"))) {
            return Optional.empty();
        }
        String account = tags.get("R");
        if (account == null || !ACCOUNT.matcher(account).matches() || !validAccount(account)) {
            return Optional.empty();
        }
        String name = tags.get("N");
        if (name == null || name.isBlank() || name.length() > MAX_NAME) {
            return Optional.empty();
        }
        Matcher amount = tags.get("I") == null ? null : AMOUNT.matcher(tags.get("I"));
        if (amount == null || !amount.matches() || tags.get("I").length() > 18) {
            return Optional.empty();
        }
        String decimals = (amount.group(2) + "00").substring(0, 2);
        long amountRsd = Long.parseLong(amount.group(1)) * 100 + Long.parseLong(decimals);
        if (amountRsd <= 0) {
            return Optional.empty();
        }
        String paymentCode = tags.get("SF");
        if (paymentCode == null || !PAYMENT_CODE.matcher(paymentCode).matches()) {
            return Optional.empty();
        }
        String purpose = tags.get("S");
        if (purpose != null && purpose.length() > MAX_PURPOSE) {
            return Optional.empty();
        }
        String reference = tags.get("RO");
        if (reference != null && !validReference(reference)) {
            return Optional.empty();
        }
        return Optional.of(new Data(account, name, amountRsd, paymentCode, purpose, reference));
    }

    public static String model97(String digits) {
        return "%02d%s".formatted(controlDigits(digits), digits);
    }

    public static boolean validAccount(String account) {
        return ACCOUNT.matcher(account).matches()
                && controlDigits(account.substring(0, 16)) == Integer.parseInt(account.substring(16));
    }

    private static boolean validReference(String value) {
        Matcher m = REFERENCE.matcher(value);
        if (!m.matches() || value.length() > 25) {
            return false;
        }
        if (!"97".equals(m.group(1))) {
            return true;
        }
        String rest = m.group(2);
        return rest.matches("\\d{3,23}") && controlDigits(rest.substring(2)) == Integer.parseInt(rest.substring(0, 2));
    }

    private static int controlDigits(String digits) {
        return 98 - new BigInteger(digits).multiply(BigInteger.valueOf(100)).mod(BigInteger.valueOf(97)).intValue();
    }

    private static String clean(String value, int max) {
        String cleaned = value.replace("|", " ").replaceAll("\\s+", " ").strip();
        return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
    }
}
