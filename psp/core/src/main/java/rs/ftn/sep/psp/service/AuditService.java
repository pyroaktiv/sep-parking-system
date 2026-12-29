package rs.ftn.sep.psp.service;

import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.ftn.sep.psp.model.AuditLog;
import rs.ftn.sep.psp.repository.AuditLogRepository;

/** Upis u audit log (PCI DSS 10.2), u istoj transakciji baze kao i promena koju beleži (O17). */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogs;

    public void log(String actorType, String actorId, String action, String entityType, String entityId,
            String outcome, Map<String, Object> details) {
        AuditLog entry = new AuditLog();
        entry.setActorType(actorType);
        entry.setActorId(actorId);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setOutcome(outcome);
        entry.setSourceIp(sourceIp());
        entry.setDetails(details);
        auditLogs.save(entry);
    }

    /** Neuspeli događaji idu u zasebnu transakciju, da ih ne poništi rollback odbijene operacije (10.2.1.4). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logFailure(String actorType, String actorId, String action, String entityType, String entityId,
            Map<String, Object> details) {
        log(actorType, actorId, action, entityType, entityId, "FAILURE", details);
    }

    public void statusChanged(String actorType, String actorId, String transactionId, String from, String to,
            String reason) {
        Map<String, Object> details = new HashMap<>();
        details.put("from", from);
        details.put("to", to);
        if (reason != null) {
            details.put("reason", reason);
        }
        log(actorType, actorId, "STATUS_CHANGED", "TRANSACTION", transactionId, "SUCCESS", details);
    }

    public void refundRequested(String actorType, String actorId, String transactionId, String globalTransactionId,
            String reason) {
        log(actorType, actorId, "REFUND_REQUESTED", "TRANSACTION", transactionId, "SUCCESS",
                Map.of("globalTransactionId", globalTransactionId, "reason", reason));
    }

    public void refundFinished(String transactionId, boolean completed, String externalRefundId) {
        log("SYSTEM", "refund", completed ? "REFUND_COMPLETED" : "REFUND_FAILED", "TRANSACTION", transactionId,
                completed ? "SUCCESS" : "FAILURE",
                externalRefundId == null ? null : Map.of("externalRefundId", externalRefundId));
    }

    private static String sourceIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                ? attrs.getRequest().getRemoteAddr()
                : null;
    }
}
