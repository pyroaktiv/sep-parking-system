package rs.ftn.sep.paypalplugin.dto;

/** Odgovor na POST /payments/refund (ugovor plug-ina). */
public record RefundResponse(Status status, String externalRefundId) {

    public enum Status { COMPLETED, PENDING, FAILED }
}
