package rs.ftn.sep.parking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.parking.model.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
