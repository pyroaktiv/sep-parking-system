package rs.ftn.sep.bank.service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import rs.ftn.sep.bank.dto.RefundResult;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.model.PaymentRequestStatus;
import rs.ftn.sep.bank.repository.AccountRepository;
import rs.ftn.sep.bank.repository.PaymentRequestRepository;

@Service
@RequiredArgsConstructor
public class RefundService {

    private final PaymentRequestRepository paymentRequests;
    private final AccountRepository accounts;
    private final AuditService audit;

    @Transactional
    public RefundResult refund(String partnerCode, UUID paymentId) {
        PaymentRequest pr = paymentRequests.findById(paymentId)
                .filter(p -> p.getMerchant().getPartner().getCode().equals(partnerCode))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (pr.getStatus() != PaymentRequestStatus.SUCCESS) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "NOT_PAID");
        }
        String refundId = pr.getGlobalTransactionId().replaceFirst("^GT-", "RF-");

        Instant now = Instant.now();
        if (paymentRequests.markRefunded(paymentId, now) == 0) {
            return new RefundResult(refundId, paymentRequests.findRefundedAt(paymentId));
        }
        accounts.credit(pr.getPayerAccount().getId(), pr.getChargedAmount());
        audit.log("PARTNER", partnerCode, "PAYMENT_REFUNDED", "PAYMENT_REQUEST", paymentId.toString(), "SUCCESS",
                Map.of("refundId", refundId, "amount", pr.getChargedAmount(), "currency", pr.getChargedCurrency()));
        return new RefundResult(refundId, now);
    }
}
