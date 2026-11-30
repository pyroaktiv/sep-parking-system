package rs.ftn.sep.bank.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.bank.model.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
