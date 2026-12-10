package rs.ftn.sep.parking.model;

import java.util.regex.Pattern;
import rs.ftn.sep.parking.exception.ApiException;

public final class Plate {

    private static final Pattern FORMAT = Pattern.compile("^[A-ZČĆŽŠĐ]{2}[0-9]{3,5}[A-ZČĆŽŠĐ]{1,2}$");

    private Plate() {
    }

    public static String normalize(String raw) {
        String plate = raw.toUpperCase().replaceAll("[\\s-]", "");
        if (!FORMAT.matcher(plate).matches()) {
            throw ApiException.badRequest("INVALID_PLATE", "Registarska oznaka nije u ispravnom formatu (npr. NS 123-AB).");
        }
        return plate;
    }
}
