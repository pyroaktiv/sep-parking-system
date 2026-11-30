package rs.ftn.sep.psp.client;

/**
 * Neuspeo poziv plug-ina. {@code rejected} znači da je spoljni sistem odbio zahtev (4xx, ugovor:
 * transakcija prelazi u ERROR); inače ishod nije poznat (mreža, timeout, 5xx) i poziv sme da se ponovi.
 */
public class PluginCallException extends RuntimeException {

    private final boolean rejected;

    public PluginCallException(boolean rejected, String message) {
        super(message);
        this.rejected = rejected;
    }

    public boolean isRejected() {
        return rejected;
    }
}
