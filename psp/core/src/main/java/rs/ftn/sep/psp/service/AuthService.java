package rs.ftn.sep.psp.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.psp.dto.PortalDtos.AccountResponse;
import rs.ftn.sep.psp.dto.PortalDtos.ChangePasswordRequest;
import rs.ftn.sep.psp.dto.PortalDtos.MfaSetupResponse;
import rs.ftn.sep.psp.exception.ApiException;
import rs.ftn.sep.psp.model.Client;
import rs.ftn.sep.psp.model.PasswordHistory;
import rs.ftn.sep.psp.model.PspUser;
import rs.ftn.sep.psp.model.Role;
import rs.ftn.sep.psp.repository.PasswordHistoryRepository;
import rs.ftn.sep.psp.repository.PspUserRepository;
import rs.ftn.sep.security.auth.StaffAuthenticator;
import rs.ftn.sep.security.auth.Totp;

/** Prijava na portal uz MFA, promena lozinke i upravljanje nalozima (PCI DSS 8.2, 8.3, 8.4). */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";

    private static final String MFA_ISSUER = "PSP portal";

    private final PspUserRepository users;
    private final PasswordHistoryRepository passwordHistory;
    private final StaffAuthenticator authenticator;
    private final PasswordEncoder passwordEncoder;
    private final FindByIndexNameSessionRepository<? extends Session> sessions;
    private final AuditService audit;
    private final SecureRandom random = new SecureRandom();

    /**
     * Odgovor je isti za svaku neuspelu prijavu, pa ne otkriva koji faktor nije prošao, da li nalog
     * postoji ni da li je zaključan (8.5.1). Izuzetak ne poništava transakciju: broj neuspelih prijava,
     * iskorišćen kod i audit zapis moraju da ostanu upisani.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public PspUser login(String username, String password, String code) {
        String name = normalize(username);
        PspUser user = users.lockByUsername(name).orElse(null);
        if (user == null) {
            authenticator.rejectUnknownUser(password);
            throw loginFailed(name, null, "UNKNOWN_USER");
        }
        String id = user.getId().toString();
        boolean wasLocked = user.getLockedUntil() != null;
        StaffAuthenticator.Result result = authenticator.login(user, password, code);
        if (result != StaffAuthenticator.Result.SUCCESS) {
            if (!wasLocked && user.getLockedUntil() != null) {
                audit.log("SYSTEM", "login", "ACCOUNT_LOCKED", "USER", id, "SUCCESS",
                        Map.of("until", user.getLockedUntil().toString()));
            }
            throw loginFailed(name, id, result.name());
        }
        if (!user.isActive() || (user.getClient() != null && !user.getClient().isActive())) {
            throw loginFailed(name, id, "INACTIVE");
        }
        user.setLastLoginAt(Instant.now());
        audit.log("USER", id, "LOGIN", "USER", id, "SUCCESS", null);
        return user;
    }

    private ApiException loginFailed(String username, String userId, String reason) {
        audit.log("USER", username.length() > 64 ? username.substring(0, 64) : username, "LOGIN_FAILED", "USER", userId,
                "FAILURE", Map.of("reason", reason));
        return new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS",
                "Prijava nije uspela. Proverite podatke i kod; posle 10 neuspelih pokušaja nalog se zaključava na 30 minuta.");
    }

    // ------------------------------------------------------------------ MFA

    @Transactional
    public MfaSetupResponse startMfaSetup(UUID id) {
        PspUser user = lockWithoutMfa(id);
        String secret = authenticator.startMfaSetup(user);
        return new MfaSetupResponse(secret, Totp.otpAuthUri(MFA_ISSUER, user.getUsername(), secret));
    }

    @Transactional
    public PspUser confirmMfaSetup(UUID id, String code) {
        PspUser user = lockWithoutMfa(id);
        if (!authenticator.confirmMfaSetup(user, code)) {
            throw ApiException.badRequest("BAD_CODE", "Kod nije ispravan. Sačekajte nov kod i pokušajte ponovo.");
        }
        audit.log("USER", id.toString(), "MFA_ENABLED", "USER", id.toString(), "SUCCESS", null);
        return user;
    }

    /** Podešen MFA ne može da se zameni, ni iz druge sesije koja je započeta pre podešavanja. */
    private PspUser lockWithoutMfa(UUID id) {
        PspUser user = users.lockById(id).orElseThrow(() -> ApiException.notFound("Korisnik"));
        if (user.isMfaEnabled()) {
            throw ApiException.conflict("MFA_ALREADY_ENABLED", "Dvofaktorska prijava je već podešena.");
        }
        return user;
    }

    // ------------------------------------------------------------------ lozinke i nalozi

    @Transactional
    public PspUser changePassword(UUID id, ChangePasswordRequest request) {
        PspUser user = get(id);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            audit.logFailure("USER", id.toString(), "PASSWORD_CHANGE_FAILED", "USER", id.toString(), null);
            throw ApiException.badRequest("BAD_CURRENT_PASSWORD", "Trenutna lozinka nije tačna.");
        }
        String password = request.newPassword();
        if (!isStrong(password)) {
            throw ApiException.badRequest("WEAK_PASSWORD", "Lozinka mora imati najmanje 12 znakova, i slova i cifre.");
        }
        if (authenticator.isRecentlyUsed(password, recentHashes(user))) {
            throw ApiException.badRequest("PASSWORD_REUSED", "Nova lozinka mora se razlikovati od poslednje 4.");
        }
        passwordHistory.save(new PasswordHistory(user, user.getPasswordHash()));
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(false);
        audit.log("USER", id.toString(), "PASSWORD_CHANGED", "USER", id.toString(), "SUCCESS", null);
        return user;
    }

    /** Trenutna lozinka i prethodne, ukupno poslednje 4. */
    private List<String> recentHashes(PspUser user) {
        List<String> hashes = new ArrayList<>();
        hashes.add(user.getPasswordHash());
        passwordHistory.findByUserIdOrderByCreatedAtDesc(user.getId(), Limit.of(StaffAuthenticator.PASSWORD_HISTORY - 1))
                .forEach(previous -> hashes.add(previous.getPasswordHash()));
        return hashes;
    }

    /** Korisnik klijenta sa privremenom lozinkom, koju mora da promeni pri prvoj prijavi. */
    @Transactional
    public String createClientUser(Client client, String fullName, String username, String createdBy) {
        String name = normalize(username);
        if (users.existsByUsername(name)) {
            throw ApiException.conflict("USERNAME_TAKEN", "Korisničko ime je zauzeto.");
        }
        String temporary = temporaryPassword();
        PspUser user = new PspUser();
        user.setRole(Role.CLIENT);
        user.setClient(client);
        user.setUsername(name);
        user.setFullName(fullName.trim());
        user.setPasswordHash(passwordEncoder.encode(temporary));
        user.setMustChangePassword(true);
        users.save(user);
        audit.log("USER", createdBy, "USER_CREATED", "USER", user.getId().toString(), "SUCCESS",
                Map.of("username", name, "role", Role.CLIENT.name(), "clientId", client.getId().toString()));
        return temporary;
    }

    /** Pregled svih naloga, sa ulogom i poslednjom prijavom (7.2.4). */
    @Transactional(readOnly = true)
    public List<AccountResponse> accounts() {
        return users.findAllByOrderByRoleAscUsernameAsc().stream().map(AccountResponse::from).toList();
    }

    /** Deaktivacija odmah ukida i započete sesije, koje su u bazi (8.2.5, O18). */
    @Transactional
    public AccountResponse setActive(UUID id, boolean active, UUID adminId) {
        if (id.equals(adminId)) {
            throw ApiException.conflict("OWN_ACCOUNT", "Ne možete da deaktivirate sopstveni nalog.");
        }
        PspUser user = users.lockById(id).orElseThrow(() -> ApiException.notFound("Korisnik"));
        user.setActive(active);
        if (!active) {
            sessions.findByPrincipalName(id.toString()).keySet().forEach(sessions::deleteById);
        }
        audit.log("USER", adminId.toString(), active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "USER", id.toString(),
                "SUCCESS", null);
        return AccountResponse.from(user);
    }

    @Transactional(readOnly = true)
    public PspUser get(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("Korisnik"));
    }

    public static boolean isStrong(String password) {
        return password.length() >= 12 && password.matches(".*\\p{L}.*") && password.matches(".*\\d.*");
    }

    private String temporaryPassword() {
        String password;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            password = sb.toString();
        } while (!isStrong(password));
        return password;
    }

    private static String normalize(String username) {
        return username.trim().toLowerCase();
    }
}
