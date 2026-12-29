package rs.ftn.sep.paypalplugin.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Porudžbina iz PayPal Orders v2 API-ja; samo polja koja plug-in čita. */
public record PaypalOrder(
        String id,
        String status,
        List<Link> links,
        @JsonProperty("purchase_units") List<PurchaseUnit> purchaseUnits) {

    public static final String APPROVED = "APPROVED";

    public record Link(String rel, String href) {
    }

    public record PurchaseUnit(Payments payments) {
    }

    public record Payments(List<Capture> captures, List<Refund> refunds) {
    }

    public record Capture(String id, String status, Money amount, @JsonProperty("create_time") Instant createTime) {
    }

    public record Refund(String id, String status) {
    }

    public record Money(@JsonProperty("currency_code") String currencyCode, BigDecimal value) {
    }

    /** Naplata; plug-in pravi porudžbinu sa jednom stavkom, pa je naplata najviše jedna. */
    public Optional<Capture> capture() {
        return payments().map(Payments::captures).flatMap(list -> list.stream().findFirst());
    }

    public Optional<Refund> refund() {
        return payments().map(Payments::refunds).flatMap(list -> list.stream().findFirst());
    }

    /** Adresa na kojoj kupac odobrava plaćanje. */
    public Optional<String> approvalUrl() {
        return links == null ? Optional.empty() : links.stream()
                .filter(l -> "payer-action".equals(l.rel()) || "approve".equals(l.rel()))
                .map(Link::href)
                .findFirst();
    }

    private Optional<Payments> payments() {
        return purchaseUnits == null ? Optional.empty()
                : purchaseUnits.stream().findFirst().map(PurchaseUnit::payments);
    }
}
