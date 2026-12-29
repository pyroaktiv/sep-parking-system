package rs.ftn.sep.plugin.api;

public record RefundResponse(Status status, String externalRefundId) {

    public enum Status {
        COMPLETED,
        PENDING,
        FAILED
    }
}
