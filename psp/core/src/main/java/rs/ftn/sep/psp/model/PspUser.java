package rs.ftn.sep.psp.model;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import rs.ftn.sep.security.auth.StaffAccount;

/** Administrator PSP-a ili korisnik klijenta (prijava na portal). */
@Entity
@Table(check = @CheckConstraint(name = "psp_user_client_check",
        constraint = "(role = 'CLIENT') = (client_id is not null)"))
@Getter
@Setter
@NoArgsConstructor
public class PspUser implements StaffAccount {

    @Id
    private UUID id = UUID.randomUUID();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role;

    /** Samo za ulogu CLIENT. */
    @ManyToOne
    private Client client;

    @Column(nullable = false, unique = true, length = 254)
    private String username;

    @Column(nullable = false, length = 60)
    private String passwordHash;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false)
    private boolean mustChangePassword;

    /** TOTP tajna, šifrovana (AES-256-GCM). */
    private byte[] mfaSecretEnc;

    @Column(nullable = false)
    private boolean mfaEnabled;

    /** Poslednji iskorišćen TOTP interval; isti kod se ne prihvata dvaput (PCI DSS 8.5.1). */
    private Long lastTotpStep;

    @Column(nullable = false, columnDefinition = "smallint")
    private int failedLoginCount;

    private Instant lockedUntil;

    @Column(nullable = false)
    private boolean active = true;

    private Instant lastLoginAt;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}
