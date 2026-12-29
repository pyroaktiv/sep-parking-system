package rs.ftn.sep.psp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.BigInteger;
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

/**
 * Jedna transakcija: nalog prodavca, plaćanje izabranim načinom i isporuka webhook-a.
 * Svaka promena statusa je uslovna: menja se samo zapis u očekivanom statusu, a istovremene
 * izmene sprečava {@code @Version} (O15).
 */
@Entity
@Table(
        uniqueConstraints = {
            @UniqueConstraint(columnNames = {"merchant_id", "merchant_order_id"}),
            @UniqueConstraint(columnNames = {"stan", "psp_timestamp"}),
            @UniqueConstraint(columnNames = {"payment_method_id", "external_id"}),
            @UniqueConstraint(columnNames = {"payment_method_id", "global_transaction_id"})
        },
        indexes = {
            @Index(columnList = "status, expires_at"),
            @Index(columnList = "webhook_status, webhook_next_attempt_at"),
            @Index(columnList = "status, next_check_at"),
            @Index(columnList = "refund_status, refund_next_attempt_at")
        })
@Getter
@Setter
@NoArgsConstructor
public class PaymentTransaction {

    // ---------------------------------------------------------------- nalog prodavca

    /** pspTransactionId; slučajan UUID, deo checkout linka. */
    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(optional = false)
    private Merchant merchant;

    @Column(name = "merchant_order_id", nullable = false, length = 64)
    private String merchantOrderId;

    @Column(nullable = false)
    private Instant merchantTimestamp;

    /** Najmanja jedinica valute (O3); nikad se ne menja posle kreiranja. */
    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(length = 140)
    private String description;

    /** Rok iz zahteva prodavca (O8). */
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TransactionStatus status = TransactionStatus.CREATED;

    @Column(length = 30)
    private String failureReason;

    // ---------------------------------------------------------------- plaćanje

    /** Postavlja se jednom, prelazom CREATED → PENDING (O7). */
    @ManyToOne
    private PaymentMethod paymentMethod;

    @Column(length = 6)
    private String stan;

    @Column(name = "psp_timestamp")
    private Instant pspTimestamp;

    /** PAYMENT_ID banke, PayPal order ID, a kod kripta ID same transakcije. */
    @Column(name = "external_id", length = 100)
    private String externalId;

    @Column(columnDefinition = "text")
    private String redirectUrl;

    /** Uplata koja je ispunila transakciju; postavlja se u prelazu u SUCCESS. */
    @Column(name = "global_transaction_id", length = 100)
    private String globalTransactionId;

    /** Trenutak izvršenja plaćanja koji javlja plug-in (O8). */
    private Instant occurredAt;

    @Column(precision = 38, scale = 0)
    private BigInteger chargedAmount;

    @Column(length = 10)
    private String chargedCurrency;

    @Column(precision = 20, scale = 10)
    private BigDecimal exchangeRate;

    /** Podaci specifični za metod; nikad kartični podaci. */
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> methodData;

    @Column(name = "next_check_at")
    private Instant nextCheckAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status", length = 10)
    private RefundStatus refundStatus;

    @Column(name = "refund_next_attempt_at")
    private Instant refundNextAttemptAt;

    @Column(length = 100)
    private String externalRefundId;

    // ---------------------------------------------------------------- isporuka webhook-a (O1)

    @Enumerated(EnumType.STRING)
    @Column(name = "webhook_status", length = 10)
    private WebhookStatus webhookStatus;

    @Column(nullable = false)
    private int webhookAttempts;

    @Column(name = "webhook_next_attempt_at")
    private Instant webhookNextAttemptAt;

    @Column(length = 200)
    private String webhookLastError;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    @Version
    private long version;
}
