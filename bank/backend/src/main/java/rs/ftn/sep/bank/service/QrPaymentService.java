package rs.ftn.sep.bank.service;

import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import rs.ftn.sep.bank.dto.QrPageResponse;
import rs.ftn.sep.bank.dto.QrPaymentResult;
import rs.ftn.sep.bank.dto.QrPreviewResponse;
import rs.ftn.sep.bank.dto.QrScanRequest;
import rs.ftn.sep.bank.model.Account;
import rs.ftn.sep.bank.model.PaymentMethod;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.repository.AccountRepository;
import rs.ftn.sep.bank.repository.PaymentRequestRepository;

@Service
@RequiredArgsConstructor
public class QrPaymentService {

    private final PaymentRequestRepository paymentRequests;
    private final AccountRepository accounts;
    private final QrRequestService qrRequests;
    private final CardPaymentService cardPaymentService;
    private final PaymentExecutionService execution;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public QrPageResponse page(UUID paymentId) {
        PaymentRequest pr = paymentRequests.findById(paymentId)
                .filter(p -> p.getMethod() == PaymentMethod.QR)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND"));
        return new QrPageResponse(pr.getId(), qrRequests.payload(pr), pr.getMerchant().getName(),
                pr.getMerchant().getAccount().getAccountNumber(), pr.getAmount(), pr.getCurrency(),
                pr.getChargedAmount(), pr.getChargedCurrency(), pr.getExchangeRate(), pr.getExpiresAt());
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public QrPreviewResponse preview(QrScanRequest request) {
        Scanned scanned = resolve(request.payload());
        PaymentRequest pr = scanned.request();
        String notPayable = notPayable(pr);
        if (notPayable != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, notPayable);
        }
        return new QrPreviewResponse(pr.getId(), scanned.data().name(), scanned.data().account(),
                pr.getChargedAmount(), pr.getChargedCurrency(), scanned.data().purpose(), scanned.data().reference(),
                pr.getExpiresAt());
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public QrPaymentResult pay(UUID userId, QrScanRequest request) {
        PaymentRequest pr = resolve(request.payload()).request();
        String notPayable = notPayable(pr);
        if (notPayable != null) {
            return result(pr, notPayable);
        }

        Account account = (request.accountId() == null
                ? accounts.findByCustomerIdOrderByAccountNumber(userId).stream()
                        .filter(a -> a.getCurrency().equals(pr.getChargedCurrency()))
                        .findFirst()
                : accounts.findByIdAndCustomerId(request.accountId(), userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "ACCOUNT_NOT_FOUND"));
        String failure = execution.charge(pr, account, "CUSTOMER", userId.toString());
        if (failure != null) {
            audit.log("CUSTOMER", userId.toString(), "QR_PAYMENT_DECLINED", "PAYMENT_REQUEST", pr.getId().toString(),
                    "FAILURE", Map.of("reason", failure));
            return result(pr, failure);
        }

        paymentRequests.saveAndFlush(pr);
        return result(pr, null);
    }

    private record Scanned(IpsQrCode.Data data, PaymentRequest request) {
    }

    private Scanned resolve(String payload) {
        IpsQrCode.Data data = IpsQrCode.parse(payload)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_QR"));
        String reference = data.reference();
        PaymentRequest pr = reference == null || !reference.startsWith(QrRequestService.MODEL) ? null
                : paymentRequests.findByQrReference(reference.substring(QrRequestService.MODEL.length()))
                        .filter(p -> p.getMethod() == PaymentMethod.QR)
                        .orElse(null);
        if (pr == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "UNKNOWN_PAYMENT");
        }
        if (!data.account().equals(pr.getMerchant().getAccount().getAccountNumber())
                || data.amountRsd() != pr.getChargedAmount()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "QR_MISMATCH");
        }
        return new Scanned(data, pr);
    }

    private String notPayable(PaymentRequest pr) {
        if (cardPaymentService.expireIfDue(pr)) {
            return "EXPIRED";
        }
        return switch (pr.getStatus()) {
            case CREATED -> null;
            case SUCCESS -> "ALREADY_PAID";
            case EXPIRED -> "EXPIRED";
            case FAILED -> pr.getFailureReason() == null ? "FAILED" : pr.getFailureReason();
        };
    }

    private static QrPaymentResult result(PaymentRequest pr, String failureReason) {
        return new QrPaymentResult(pr.getId(), pr.getStatus(), failureReason, pr.getChargedAmount(),
                pr.getChargedCurrency(), pr.getGlobalTransactionId(), pr.getAcquirerTimestamp());
    }
}
