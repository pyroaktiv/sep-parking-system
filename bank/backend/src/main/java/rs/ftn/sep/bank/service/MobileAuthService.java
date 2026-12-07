package rs.ftn.sep.bank.service;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import rs.ftn.sep.bank.model.Account;
import rs.ftn.sep.bank.model.BankUser;
import rs.ftn.sep.bank.model.Role;
import rs.ftn.sep.bank.repository.AccountRepository;
import rs.ftn.sep.bank.repository.BankUserRepository;

@Service
@RequiredArgsConstructor
public class MobileAuthService {

    private final BankUserRepository users;
    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public BankUser login(String username, String password) {
        String name = username.strip().toLowerCase(Locale.ROOT);
        BankUser user = users.findByUsername(name)
                .filter(u -> u.getRole() == Role.CUSTOMER && u.isActive())
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .orElse(null);
        if (user == null) {
            audit.log("USER", name.length() > 64 ? name.substring(0, 64) : name, "LOGIN_FAILED", "USER", null, "FAILURE", null);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS");
        }
        audit.log("USER", user.getId().toString(), "LOGIN", "USER", user.getId().toString(), "SUCCESS", null);
        return user;
    }

    @Transactional(readOnly = true)
    public BankUser get(UUID userId) {
        return users.findById(userId).filter(BankUser::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED"));
    }

    @Transactional(readOnly = true)
    public List<Account> accounts(UUID userId) {
        return accounts.findByCustomerIdOrderByAccountNumber(userId);
    }
}
