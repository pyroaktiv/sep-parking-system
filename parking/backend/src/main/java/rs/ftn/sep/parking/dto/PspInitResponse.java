package rs.ftn.sep.parking.dto;

import java.util.UUID;

public record PspInitResponse(UUID pspTransactionId, String checkoutUrl) {
}
