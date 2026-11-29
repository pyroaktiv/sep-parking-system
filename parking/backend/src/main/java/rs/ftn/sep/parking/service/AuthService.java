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
import rs.ftn.sep.parking.model.User;
import rs.ftn.sep.parking.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public User register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("EMAIL_TAKEN", "Nalog sa ovom e-poštom već postoji.");
        }
        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        return users.save(user);
    }

    public void createInitialAdmin(String password) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        User admin = new User();
        admin.setEmail("admin@parking.local");
        admin.setFullName("Administrator parkinga");
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        admin.setMustChangePassword(true);
        users.save(admin);
    }

    public User login(String email, String password) {
        return users.findByEmail(email.trim().toLowerCase())
                .filter(user -> passwordEncoder.matches(password, user.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS",
                        "Pogrešna e-pošta ili lozinka."));
    }

    public User changePassword(UUID id, ChangePasswordRequest request) {
        User user = get(id);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("BAD_CURRENT_PASSWORD", "Trenutna lozinka nije tačna.");
        }
        String password = request.newPassword();
        if (!password.matches(".*\\p{L}.*") || !password.matches(".*\\d.*")) {
            throw ApiException.badRequest("WEAK_PASSWORD", "Lozinka mora sadržati i slova i cifre.");
        }
        if (password.equals(request.currentPassword())) {
            throw ApiException.badRequest("SAME_PASSWORD", "Nova lozinka mora se razlikovati od trenutne.");
        }
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(false);
        return users.save(user);
    }

    public User get(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("Korisnik"));
    }
}
