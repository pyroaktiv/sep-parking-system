package rs.ftn.sep.bank.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    private Account account;

    @Column(nullable = false, unique = true)
    private byte[] panHash;

    @Column(nullable = false, length = 6)
    private String panBin;

    @Column(nullable = false, length = 4)
    private String panLast4;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private CardBrand brand;

    @Column(nullable = false)
    private int expiryMonth;

    @Column(nullable = false)
    private int expiryYear;

    @Column(nullable = false)
    private String cardholderName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CardStatus status = CardStatus.ACTIVE;

    @CreationTimestamp
    private Instant createdAt;

    public String maskedPan() {
        return panBin.substring(0, 4) + " " + panBin.substring(4) + "•• •••• " + panLast4;
    }
}
