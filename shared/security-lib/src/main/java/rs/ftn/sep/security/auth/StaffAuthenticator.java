package rs.ftn.sep.security.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.OptionalLong;
import org.springframework.security.crypto.password.PasswordEncoder;
import rs.ftn.sep.security.crypto.SecretCipher;

/**
 * Prijava osoblja: lozinka i TOTP kod, uz zaključavanje naloga (PCI DSS 8.3.4, 8.3.7, 8.4, 8.5.1).
 * Metode menjaju samo prosleđeni nalog, pa pozivalac mora da ga učita sa zaključanim redom baze
 * (SELECT … FOR UPDATE): u suprotnom bi dve istovremene prijave mogle da iskoriste isti kod.
 */
public class StaffAuthenticator {

    public static final int PASSWORD_HISTORY = 4;

    private static final int MAX_FAILED_LOGINS = 10;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(30);

    public enum Result { SUCCESS, BAD_PASSWORD, BAD_CODE, LOCKED }

    private final PasswordEncoder passwordEncoder;
    private final SecretCipher cipher;
    private final String unknownUserHash;

    public StaffAuthenticator(PasswordEncoder passwordEncoder, SecretCipher cipher) {
        this.passwordEncoder = passwordEncoder;
        this.cipher = cipher;
        this.unknownUserHash = passwordEncoder.encode(SecretCipher.toBase64(cipher.newKey()));
    }

    /** Kod se traži tek kada je MFA uključen; do tada nalog sme samo da ga podesi. */
    public Result login(StaffAccount account, String password, String code) {
        Instant now = Instant.now();
        if (account.getLockedUntil() != null) {
            if (account.getLockedUntil().isAfter(now)) {
                return Result.LOCKED;
            }
            unlock(account);
        }
        if (!passwordEncoder.matches(password, account.getPasswordHash())) {
            return failed(account, now, Result.BAD_PASSWORD);
        }
        if (account.isMfaEnabled() && !useCode(account, code, now)) {
            return failed(account, now, Result.BAD_CODE);
        }
        unlock(account);
        return Result.SUCCESS;
    }

    /** Za nepostojeći nalog: troši isto vreme kao prava provera, da odgovor ne otkrije da nalog ne postoji. */
    public void rejectUnknownUser(String password) {
        passwordEncoder.matches(password, unknownUserHash);
    }

    /** Nova TOTP tajna u base32 obliku. MFA važi tek kada korisnik potvrdi prvi kod. */
    public String startMfaSetup(StaffAccount account) {
        byte[] secret = Totp.newSecret();
        account.setMfaSecretEnc(cipher.encrypt(secret));
        account.setLastTotpStep(null);
        return Totp.base32(secret);
    }

    public boolean confirmMfaSetup(StaffAccount account, String code) {
        if (account.getMfaSecretEnc() == null || !useCode(account, code, Instant.now())) {
            return false;
        }
        account.setMfaEnabled(true);
        return true;
    }

    /** Da li je lozinka jedna od prosleđenih (trenutna i prethodne), ukupno poslednjih {@link #PASSWORD_HISTORY}. */
    public boolean isRecentlyUsed(String password, Collection<String> recentHashes) {
        return recentHashes.stream().anyMatch(hash -> passwordEncoder.matches(password, hash));
    }

    private boolean useCode(StaffAccount account, String code, Instant now) {
        OptionalLong step = Totp.verify(cipher.decrypt(account.getMfaSecretEnc()), code, account.getLastTotpStep(), now);
        step.ifPresent(account::setLastTotpStep);
        return step.isPresent();
    }

    private static Result failed(StaffAccount account, Instant now, Result result) {
        account.setFailedLoginCount(account.getFailedLoginCount() + 1);
        if (account.getFailedLoginCount() >= MAX_FAILED_LOGINS) {
            account.setLockedUntil(now.plus(LOCK_DURATION));
        }
        return result;
    }

    private static void unlock(StaffAccount account) {
        account.setFailedLoginCount(0);
        account.setLockedUntil(null);
    }
}
