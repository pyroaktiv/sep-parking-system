package rs.ftn.sep.psp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnTransformer;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Audit log i istorija statusa (O17). Tabelu u šemi audit pravi init.sql: vlasnik je postgres, a
 * aplikacija ima samo INSERT i SELECT (PCI DSS 10.3.2).
 */
@Entity
@Table(schema = "audit")
@Immutable
@Getter
@Setter
@NoArgsConstructor
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant occurredAt = Instant.now();

    /** USER, API_CLIENT, PLUGIN, CUSTOMER, SYSTEM. */
    @Column(nullable = false, length = 20)
    private String actorType;

    @Column(length = 64)
    private String actorId;

    @Column(nullable = false, length = 50)
    private String action;

    @Column(length = 30)
    private String entityType;

    @Column(length = 64)
    private String entityId;

    @Column(nullable = false, length = 10)
    private String outcome;

    @Column(columnDefinition = "inet")
    @ColumnTransformer(write = "cast(? as inet)")
    private String sourceIp;

    /** Nikad lozinke, tajne ni kartični podaci. */
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> details;
}
