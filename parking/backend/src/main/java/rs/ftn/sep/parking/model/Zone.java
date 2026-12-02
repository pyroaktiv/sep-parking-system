package rs.ftn.sep.parking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Zone {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ZoneType type;

    @Column(length = 200)
    private String address;

    @Column(nullable = false, length = 7)
    private String color;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private int regularUnitMinutes;

    @Column(nullable = false)
    private long regularUnitPrice;

    @Column(nullable = false)
    private int maxRegularUnits;

    @Column(nullable = false)
    private int extendedUnitMinutes;

    @Column(nullable = false)
    private long extendedUnitPrice;

    @Column(nullable = false)
    private int maxExtendedUnits;

    @Column(nullable = false)
    private LocalTime billingStart;

    @Column(nullable = false)
    private LocalTime billingEnd;

    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;
}
