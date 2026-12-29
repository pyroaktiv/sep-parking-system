package rs.ftn.sep.psp.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import rs.ftn.sep.psp.model.AuditLog;

public record AuditPage(List<Entry> entries, int page, boolean hasNext) {

    public record Entry(long id, Instant occurredAt, String actorType, String actorId, String action, String entityType,
            String entityId, String outcome, String sourceIp, Map<String, Object> details) {

        public static Entry from(AuditLog a) {
            return new Entry(a.getId(), a.getOccurredAt(), a.getActorType(), a.getActorId(), a.getAction(),
                    a.getEntityType(), a.getEntityId(), a.getOutcome(), a.getSourceIp(), a.getDetails());
        }
    }
}
