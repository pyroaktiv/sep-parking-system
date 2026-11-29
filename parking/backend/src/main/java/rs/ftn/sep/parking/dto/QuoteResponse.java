package rs.ftn.sep.parking.dto;

public record QuoteResponse(int units, int minutes, long amount, String currency, boolean billingOpen) {
}
