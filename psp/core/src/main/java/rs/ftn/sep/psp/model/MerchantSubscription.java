package rs.ftn.sep.psp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/** Pretplata prodavca na način plaćanja, sa podešavanjima iz deskriptora plug-ina. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"merchant_id", "payment_method_id"}))
@Getter
@Setter
@NoArgsConstructor
public class MerchantSubscription {

    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(optional = false)
    private Merchant merchant;

    @ManyToOne(optional = false)
    private PaymentMethod paymentMethod;

    /** Npr. bankMerchantId za karticu i QR. Nisu tajni, pa se ne šifruju. */
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> settings;

    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}
