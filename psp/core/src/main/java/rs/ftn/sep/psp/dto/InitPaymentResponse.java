package rs.ftn.sep.psp.dto;

import java.util.UUID;

public record InitPaymentResponse(UUID pspTransactionId, String checkoutUrl) {
}
