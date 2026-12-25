package rs.ftn.sep.parking.model;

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

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> details;
}
