package rs.ftn.sep.bank.service;

import java.time.Instant;
import java.time.YearMonth;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import rs.ftn.sep.bank.dto.CardPaymentForm;
import rs.ftn.sep.bank.dto.PaymentPageResponse;
import rs.ftn.sep.bank.dto.PaymentResult;
import rs.ftn.sep.bank.model.Card;
import rs.ftn.sep.bank.model.CardStatus;
import rs.ftn.sep.bank.model.PaymentMethod;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.model.PaymentRequestStatus;
import rs.ftn.sep.bank.repository.CardRepository;
import rs.ftn.sep.bank.repository.PaymentRequestRepository;

@Service
@RequiredArgsConstructor
public class CardPaymentService {

    private final PaymentRequestRepository paymentRequests;
    private final CardRepository cards;
    private final PanHasher panHasher;
    private final CvvService cvvService;
    private final PaymentExecutionService execution;

    @Transactional
    public PaymentPageResponse page(UUID paymentId) {
        PaymentRequest pr = find(paymentId);
        expireIfDue(pr);
        return new PaymentPageResponse(pr.getId(), pr.getMethod(), pr.getMerchant().getName(), pr.getAmount(),
                pr.getCurrency(), pr.getExpiresAt(), pr.getStatus(),
                pr.getStatus() == PaymentRequestStatus.CREATED ? null : redirectUrl(pr),
                pr.getChargedAmount(), pr.getChargedCurrency(), pr.getExchangeRate());
    }

    @Transactional
    public PaymentResult pay(UUID paymentId, CardPaymentForm form) {
        PaymentRequest pr = find(paymentId);
        if (pr.getMethod() != PaymentMethod.CARD) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (expireIfDue(pr) || pr.getStatus() != PaymentRequestStatus.CREATED) {
            return result(pr);
        }

        String pan = form.pan() == null ? "" : form.pan().replaceAll("[\\s-]", "");
        YearMonth expiry = CardExpiry.parse(form.expiry()).orElse(null);
        if (!LuhnValidator.isValid(pan) || expiry == null || form.cvv() == null || !form.cvv().matches("\\d{3}")
                || form.cardholderName() == null || form.cardholderName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_FORM");
        }

        Card card = cards.findByPanHash(panHasher.hash(pan)).orElse(null);
        String failure = checkCard(card, pan, expiry, form);
        if (card != null) {
            pr.setCard(card);
            pr.setPayerAccount(card.getAccount());
        }
        if (failure == null) {
            failure = execution.charge(pr, card.getAccount(), "CUSTOMER", null);
        }
        if (failure != null) {
            execution.finish(pr, PaymentRequestStatus.FAILED, failure, "CUSTOMER", null);
        }
        paymentRequests.saveAndFlush(pr);
        return result(pr);
    }

    @Transactional
    public PaymentResult cancel(UUID paymentId) {
        PaymentRequest pr = find(paymentId);
        if (!expireIfDue(pr) && pr.getStatus() == PaymentRequestStatus.CREATED) {
            execution.finish(pr, PaymentRequestStatus.FAILED, "CANCELLED", "CUSTOMER", null);
            paymentRequests.saveAndFlush(pr);
        }
        return result(pr);
    }

    @Transactional
    public boolean expireIfDue(PaymentRequest pr) {
        if (pr.getStatus() != PaymentRequestStatus.CREATED || pr.getExpiresAt().isAfter(Instant.now())) {
            return false;
        }
        execution.finish(pr, PaymentRequestStatus.EXPIRED, null, "SYSTEM", null);
        paymentRequests.saveAndFlush(pr);
        return true;
    }

    private String checkCard(Card card, String pan, YearMonth expiry, CardPaymentForm form) {
        if (card == null || card.getStatus() != CardStatus.ACTIVE
                || card.getExpiryMonth() != expiry.getMonthValue() || card.getExpiryYear() != expiry.getYear()
                || !normalize(card.getCardholderName()).equals(normalize(form.cardholderName()))
                || !cvvService.matches(pan, card.getExpiryMonth(), card.getExpiryYear(), form.cvv())) {
            return "INVALID_CARD";
        }
        if (CardExpiry.isExpired(expiry)) {
            return "EXPIRED_CARD";
        }
        return null;
    }

    private PaymentRequest find(UUID paymentId) {
        return paymentRequests.findById(paymentId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private PaymentResult result(PaymentRequest pr) {
        return new PaymentResult(pr.getStatus(), pr.getFailureReason(), redirectUrl(pr), pr.getAmount(), pr.getCurrency(),
                pr.getChargedAmount(), pr.getChargedCurrency(), pr.getExchangeRate());
    }

    private static String redirectUrl(PaymentRequest pr) {
        return pr.getMerchant().getPartner().getReturnUrl() + "?paymentId=" + pr.getId();
    }

    private static String normalize(String name) {
        return name.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }
}
