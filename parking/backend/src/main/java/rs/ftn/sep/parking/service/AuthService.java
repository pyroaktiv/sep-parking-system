package rs.ftn.sep.parking.service;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import rs.ftn.sep.parking.dto.ChangePasswordRequest;
import rs.ftn.sep.parking.dto.RegisterRequest;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.Role;
import rs.ftn.sep.parking.model.AppUser;
import rs.ftn.sep.parking.repository.AppUserRepository;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AppUser register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByUsername(email)) {
            throw ApiException.conflict("EMAIL_TAKEN", "Nalog sa ovom e-poštom već postoji.");
        }
        requireLettersAndDigits(request.password());
        AppUser user = new AppUser();
        user.setUsername(email);
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        return users.save(user);
    }

    public void createInitialAdmin(String password) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        AppUser admin = new AppUser();
        admin.setUsername("admin@parking.local");
        admin.setFullName("Administrator parkinga");
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        admin.setMustChangePassword(true);
        users.save(admin);
    }

    public AppUser login(String email, String password) {
        return users.findByUsername(email.trim().toLowerCase())
                .filter(user -> passwordEncoder.matches(password, user.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS",
                        "Pogrešna e-pošta ili lozinka."));
    }

    public AppUser changePassword(UUID id, ChangePasswordRequest request) {
        AppUser user = get(id);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("BAD_CURRENT_PASSWORD", "Trenutna lozinka nije tačna.");
        }
        String password = request.newPassword();
        requireLettersAndDigits(password);
        if (password.equals(request.currentPassword())) {
            throw ApiException.badRequest("SAME_PASSWORD", "Nova lozinka mora se razlikovati od trenutne.");
        }
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(false);
        return users.save(user);
    }

    private void requireLettersAndDigits(String password) {
        if (!password.matches(".*\\p{L}.*") || !password.matches(".*\\d.*")) {
            throw ApiException.badRequest("WEAK_PASSWORD", "Lozinka mora sadržati i slova i cifre.");
        }
    }

    public AppUser get(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("Korisnik"));
    }
}
