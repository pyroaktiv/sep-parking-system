package rs.ftn.sep.psp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

/** Prethodna lozinka korisnika; nova ne sme da se poklopi ni sa jednom od poslednje 4 (PCI DSS 8.3.7). */
@Entity
@Getter
@NoArgsConstructor
public class PasswordHistory {

    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private PspUser user;

    @Column(nullable = false, length = 60)
    private String passwordHash;

    @CreationTimestamp
    @Column(nullable = false)
    private Instant createdAt;

    public PasswordHistory(PspUser user, String passwordHash) {
        this.user = user;
        this.passwordHash = passwordHash;
    }
}
