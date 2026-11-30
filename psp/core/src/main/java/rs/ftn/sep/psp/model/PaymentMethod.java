package rs.ftn.sep.psp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import rs.ftn.sep.plugin.api.PluginDescriptor;

/** Registar plug-inova: jedan red je jedan način plaćanja (O9). */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class PaymentMethod {

    @Id
    private UUID id = UUID.randomUUID();

    /** CARD, QR, PAYPAL, CRYPTO; ujedno X-Client-Id plug-ina. */
    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(length = 500)
    private String logoUrl;

    /** Logo preuzet sa plug-ina, da checkout ne zavisi od njegove dostupnosti. */
    private byte[] logo;

    @Column(length = 50)
    private String logoContentType;

    /** Adresa plug-ina, npr. https://bank-plugin:8451/card. */
    @Column(nullable = false, length = 500)
    private String baseUrl;

    /** Lista settings iz deskriptora; po njoj portal iscrtava formu pretplate. */
    @JdbcTypeCode(SqlTypes.JSON)
    private List<PluginDescriptor.Setting> settingsSchema;

    /** HMAC ključ plug-ina, AES-256-GCM (O12). */
    @Column(nullable = false)
    private byte[] pluginSecretEnc;

    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}
