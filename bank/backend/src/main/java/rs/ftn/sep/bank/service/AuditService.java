package rs.ftn.sep.bank.service;

import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.ftn.sep.bank.model.AuditLog;
import rs.ftn.sep.bank.repository.AuditLogRepository;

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

    private static String sourceIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest().getRemoteAddr()
                : null;
    }

    public void statusChanged(String actorType, String actorId, String paymentId, String from, String to, String reason) {
        log(actorType, actorId, "STATUS_CHANGED", "PAYMENT_REQUEST", paymentId, "SUCCESS",
                reason == null ? Map.of("from", from, "to", to) : Map.of("from", from, "to", to, "reason", reason));
    }
}
