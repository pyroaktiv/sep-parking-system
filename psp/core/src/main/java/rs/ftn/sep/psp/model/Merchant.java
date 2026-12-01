package rs.ftn.sep.psp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Prodavac: MERCHANT_ID i API_KEY iz Tabele 1, sa svojim adresama i pretplatama (O6). */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Merchant {

    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(optional = false)
    private Client client;

    /** MERCHANT_ID; stiže u zaglavlju X-Client-Id. */
    @Column(nullable = false, unique = true, length = 30)
    private String merchantCode;

    @Column(nullable = false, length = 100)
    private String name;

    /** API_KEY: HMAC tajna, AES-256-GCM. Istom tajnom PSP potpisuje webhook-ove. */
    @Column(nullable = false)
    private byte[] apiSecretEnc;

    /** Pri rotaciji stari ključ važi još 24 sata (PCI DSS 8.6.3). */
    private byte[] previousApiSecretEnc;

    private Instant previousApiSecretValidUntil;

    @Column(nullable = false, length = 500)
    private String webhookUrl;

    @Column(nullable = false, length = 500)
    private String successUrl;

    @Column(nullable = false, length = 500)
    private String failedUrl;

    @Column(nullable = false, length = 500)
    private String errorUrl;

    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}
