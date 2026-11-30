package rs.ftn.sep.bank.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"merchant_id", "stan", "psp_timestamp"}))
@Getter
@Setter
@NoArgsConstructor
public class PaymentRequest {

    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(optional = false)
    private Merchant merchant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PaymentMethod method;

    @Column(nullable = false, length = 6)
    private String stan;

    @Column(name = "psp_timestamp", nullable = false)
    private Instant pspTimestamp;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 3)
    private String currency;

    private Long chargedAmount;

    @Column(length = 3)
    private String chargedCurrency;

    @Column(precision = 20, scale = 10)
    private BigDecimal exchangeRate;

    @Column(unique = true, length = 20)
    private String qrReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PaymentRequestStatus status = PaymentRequestStatus.CREATED;

    @Column(length = 30)
    private String failureReason;

    @Column(nullable = false)
    private Instant expiresAt;

    @ManyToOne
    private Account payerAccount;

    @ManyToOne
    private Card card;

    @Column(unique = true, length = 40)
    private String globalTransactionId;

    private Instant acquirerTimestamp;

    private Instant refundedAt;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    @Version
    private long version;
}
