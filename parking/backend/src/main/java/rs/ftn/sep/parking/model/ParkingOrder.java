package rs.ftn.sep.parking.model;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(indexes = {
            @Index(name = "parking_order_status_expires_at", columnList = "status, expires_at"),
            @Index(name = "parking_order_refund_status", columnList = "refund_status")
        },
        check = @CheckConstraint(name = "parking_order_amount_check", constraint = "amount = units * unit_price"))
@Getter
@Setter
@NoArgsConstructor
public class ParkingOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    private AppUser user;

    @Column(nullable = false, length = 12)
    private String plate;

    @ManyToOne(optional = false)
    private ParkingArea parkingArea;

    @ManyToOne
    private ParkingSession session;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OrderType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private UnitKind unitKind;

    @Column(nullable = false, columnDefinition = "smallint")
    private int units;

    @Column(nullable = false, columnDefinition = "smallint")
    private int unitMinutes;

    @Column(nullable = false)
    private long unitPrice;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, columnDefinition = "char(3)")
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(length = 30)
    private String failureReason;

    @Column(nullable = false)
    private Instant expiresAt;

    private UUID pspTransactionId;

    @Column(columnDefinition = "text")
    private String checkoutUrl;

    @Column(length = 20)
    private String paymentMethod;

    @Column(length = 100)
    private String globalTransactionId;

    private Instant paidAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private RefundStatus refundStatus;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @Version
    private long version;
}
