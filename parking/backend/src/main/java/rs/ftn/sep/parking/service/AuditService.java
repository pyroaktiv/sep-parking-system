package rs.ftn.sep.parking.service;

import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.ftn.sep.parking.model.AuditLog;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.repository.AuditLogRepository;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogs;

    @Transactional(propagation = Propagation.MANDATORY)
    public void log(String actorType, String actorId, String action, String entityType, String entityId,
                    Map<String, Object> details) {
        save(actorType, actorId, action, entityType, entityId, "SUCCESS", details);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logFailure(String actorType, String actorId, String action, String entityType, String entityId,
                           Map<String, Object> details) {
        save(actorType, actorId, action, entityType, entityId, "FAILURE", details);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void orderStatusChanged(String actorType, String actorId, String orderId, OrderStatus from, OrderStatus to,
                                   String reason) {
        Map<String, Object> details = new HashMap<>();
        details.put("from", from);
        details.put("to", to);
        if (reason != null) {
            details.put("reason", reason);
        }
        log(actorType, actorId, "STATUS_CHANGED", "ORDER", orderId, details);
    }

    private void save(String actorType, String actorId, String action, String entityType, String entityId,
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
}
