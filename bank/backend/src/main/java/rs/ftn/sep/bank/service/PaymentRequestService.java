package rs.ftn.sep.bank.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import rs.ftn.sep.bank.config.BankProperties;
import rs.ftn.sep.bank.dto.CreatePaymentRequest;
import rs.ftn.sep.bank.dto.PaymentRequestCreated;
import rs.ftn.sep.bank.dto.PaymentStatusResponse;
import rs.ftn.sep.bank.model.Merchant;
import rs.ftn.sep.bank.model.PaymentMethod;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.model.PaymentRequestStatus;
import rs.ftn.sep.bank.repository.MerchantRepository;
import rs.ftn.sep.bank.repository.PaymentRequestRepository;

@Service
@RequiredArgsConstructor
public class PaymentRequestService {

    private static final Duration MAX_FORM_LIFETIME = Duration.ofMinutes(10);

    private final MerchantRepository merchants;
    private final PaymentRequestRepository paymentRequests;
    private final AuditService audit;
    private final BankProperties bank;
    private final QrRequestService qrRequests;

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public PaymentRequestCreated create(String partnerCode, CreatePaymentRequest request) {
        Merchant merchant = merchants.findByMerchantId(request.merchantId())
                .filter(Merchant::isActive)
                .filter(m -> m.getPartner().getCode().equals(partnerCode))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "UNKNOWN_MERCHANT"));

        var existing = paymentRequests.findByMerchantAndStanAndPspTimestamp(merchant, request.stan(), request.pspTimestamp());
        if (existing.isPresent()) {
            PaymentRequest pr = existing.get();
            if (pr.getAmount() != request.amount() || !pr.getCurrency().equals(request.currency())
                    || pr.getMethod() != request.method()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            return created(pr);
        }

        if (request.method() == PaymentMethod.QR
                && !ExchangeRateService.RSD.equals(merchant.getAccount().getCurrency())) {
            audit.log("PARTNER", partnerCode, "PAYMENT_REQUEST_REJECTED", "MERCHANT", merchant.getMerchantId(), "FAILURE",
                    Map.of("reason", "QR_REQUIRES_RSD_ACCOUNT", "stan", request.stan()));
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "QR_REQUIRES_RSD_ACCOUNT");
        }

        Instant now = Instant.now();
        if (!request.expiresAt().isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "EXPIRED");
        }
        Instant maxExpiry = now.plus(MAX_FORM_LIFETIME);

        PaymentRequest pr = new PaymentRequest();
        pr.setMerchant(merchant);
        pr.setMethod(request.method());
        pr.setStan(request.stan());
        pr.setPspTimestamp(request.pspTimestamp());
        pr.setAmount(request.amount());
        pr.setCurrency(request.currency());
        pr.setExpiresAt(request.expiresAt().isBefore(maxExpiry) ? request.expiresAt() : maxExpiry);
        if (pr.getMethod() == PaymentMethod.QR) {
            qrRequests.prepare(pr);
        }
        paymentRequests.save(pr);

        audit.log("PARTNER", partnerCode, "PAYMENT_REQUEST_CREATED", "PAYMENT_REQUEST", pr.getId().toString(), "SUCCESS",
                Map.of("merchantId", merchant.getMerchantId(), "method", pr.getMethod().name(),
                        "amount", pr.getAmount(), "currency", pr.getCurrency(), "stan", pr.getStan()));
        return created(pr);
    }

    @Transactional(readOnly = true)
    public PaymentStatusResponse statusById(String partnerCode, UUID paymentId) {
        return paymentRequests.findById(paymentId)
                .filter(pr -> pr.getMerchant().getPartner().getCode().equals(partnerCode))
                .map(PaymentRequestService::toStatus)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public PaymentStatusResponse statusByStan(String partnerCode, String merchantId, String stan, Instant pspTimestamp) {
        return merchants.findByMerchantId(merchantId)
                .filter(m -> m.getPartner().getCode().equals(partnerCode))
                .flatMap(m -> paymentRequests.findByMerchantAndStanAndPspTimestamp(m, stan, pspTimestamp))
                .map(PaymentRequestService::toStatus)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public static PaymentStatusResponse toStatus(PaymentRequest pr) {
        PaymentRequestStatus status = pr.getStatus() == PaymentRequestStatus.CREATED && !pr.getExpiresAt().isAfter(Instant.now())
                ? PaymentRequestStatus.EXPIRED
                : pr.getStatus();
        return new PaymentStatusResponse(pr.getMethod(), pr.getId(), pr.getStan(), pr.getPspTimestamp(), status,
                pr.getFailureReason(), pr.getGlobalTransactionId(), pr.getAcquirerTimestamp(),
                pr.getChargedAmount(), pr.getChargedCurrency(), pr.getExchangeRate());
    }

    private PaymentRequestCreated created(PaymentRequest pr) {
        return new PaymentRequestCreated(pr.getId(), bank.publicUrl() + "/pay/" + pr.getId(), pr.getExpiresAt());
    }
}
