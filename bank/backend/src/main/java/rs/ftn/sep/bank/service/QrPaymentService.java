package rs.ftn.sep.bank.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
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
import rs.ftn.sep.bank.model.PaymentRequestStatus;
import rs.ftn.sep.bank.repository.AccountRepository;
import rs.ftn.sep.bank.repository.PaymentRequestRepository;

@Service
@RequiredArgsConstructor
public class QrPaymentService {

    private static final DateTimeFormatter GT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final PaymentRequestRepository paymentRequests;
    private final AccountRepository accounts;
    private final QrRequestService qrRequests;
    private final CardPaymentService cardPaymentService;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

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
        if (!account.getCurrency().equals(pr.getChargedCurrency())) {
            return result(pr, "UNSUPPORTED_CURRENCY");
        }

        if (accounts.reserve(account.getId(), pr.getChargedAmount()) == 0) {
            audit.log("CUSTOMER", userId.toString(), "QR_PAYMENT_DECLINED", "PAYMENT_REQUEST", pr.getId().toString(),
                    "FAILURE", Map.of("reason", "INSUFFICIENT_FUNDS"));
            return result(pr, "INSUFFICIENT_FUNDS");
        }

        pr.setPayerAccount(account);
        pr.setGlobalTransactionId(newGlobalTransactionId());
        pr.setAcquirerTimestamp(Instant.now());
        pr.setStatus(PaymentRequestStatus.SUCCESS);
        pr.setFailureReason(null);
        audit.statusChanged("CUSTOMER", userId.toString(), pr.getId().toString(),
                PaymentRequestStatus.CREATED.name(), PaymentRequestStatus.SUCCESS.name(), null);
        events.publishEvent(new PaymentFinishedEvent(pr.getId()));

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

    private static String newGlobalTransactionId() {
        byte[] random = new byte[5];
        ThreadLocalRandom.current().nextBytes(random);
        return "GT-" + LocalDate.now(ZoneOffset.UTC).format(GT_DATE) + "-" + HexFormat.of().withUpperCase().formatHex(random);
    }
}
