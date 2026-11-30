package rs.ftn.sep.psp.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.psp.dto.PortalDtos.ChangePasswordRequest;
import rs.ftn.sep.psp.exception.ApiException;
import rs.ftn.sep.psp.model.Client;
import rs.ftn.sep.psp.model.PspUser;
import rs.ftn.sep.psp.model.Role;
import rs.ftn.sep.psp.repository.PspUserRepository;

/** Prijava na portal, promena lozinke i kreiranje korisnika sa privremenom lozinkom (PCI DSS 8.2, 8.3). */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";

    private final PspUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    public PspUser login(String username, String password) {
        String name = normalize(username);
        PspUser user = users.findByUsername(name)
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .filter(u -> u.isActive() && (u.getClient() == null || u.getClient().isActive()))
                .orElse(null);
        if (user == null) {
            audit.logFailure("USER", name.length() > 64 ? name.substring(0, 64) : name, "LOGIN_FAILED", "USER", null, null);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Pogrešno korisničko ime ili lozinka.");
        }
        user.setLastLoginAt(Instant.now());
        audit.log("USER", user.getId().toString(), "LOGIN", "USER", user.getId().toString(), "SUCCESS", null);
        return user;
    }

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
        if (password.equals(request.currentPassword())) {
            throw ApiException.badRequest("SAME_PASSWORD", "Nova lozinka mora se razlikovati od trenutne.");
        }
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(false);
        audit.log("USER", id.toString(), "PASSWORD_CHANGED", "USER", id.toString(), "SUCCESS", null);
        return user;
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
