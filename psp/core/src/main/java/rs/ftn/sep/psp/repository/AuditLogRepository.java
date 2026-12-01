package rs.ftn.sep.psp.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.psp.model.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
