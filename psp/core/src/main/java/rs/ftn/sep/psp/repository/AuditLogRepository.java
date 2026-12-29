package rs.ftn.sep.psp.repository;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import rs.ftn.sep.psp.model.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("select a from AuditLog a where (:action = '' or a.action = :action) "
            + "and (:outcome = '' or a.outcome = :outcome) order by a.id desc")
    Slice<AuditLog> search(String action, String outcome, Pageable page);

    @Query("select distinct a.action from AuditLog a order by a.action")
    List<String> findActions();
}
