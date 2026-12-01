package rs.ftn.sep.psp.model;

/** CREATED → PENDING (izabran način plaćanja) → SUCCESS / FAILED / ERROR / EXPIRED; iz CREATED još FAILED i EXPIRED. */
public enum TransactionStatus {
    CREATED,
    PENDING,
    SUCCESS,
    FAILED,
    ERROR,
    EXPIRED;

    public boolean isFinal() {
        return this != CREATED && this != PENDING;
    }
}
