package rs.ftn.sep.psp.service;

import java.math.BigInteger;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.psp.config.PspProperties;
import rs.ftn.sep.psp.dto.InitPaymentRequest;
import rs.ftn.sep.psp.exception.ApiException;
import rs.ftn.sep.psp.model.Merchant;
import rs.ftn.sep.psp.model.MerchantSubscription;
import rs.ftn.sep.psp.model.PaymentTransaction;
import rs.ftn.sep.psp.model.RefundStatus;
import rs.ftn.sep.psp.model.TransactionStatus;
import rs.ftn.sep.psp.model.WebhookStatus;
import rs.ftn.sep.psp.repository.MerchantRepository;
import rs.ftn.sep.psp.repository.MerchantSubscriptionRepository;
import rs.ftn.sep.psp.repository.PaymentTransactionRepository;

/**
 * Transakcija i njeni statusi. psp-core je jedini koji menja status transakcije; svaki prelaz je
 * uslovan (O15), upisuje se u audit log (O17) i u istoj transakciji baze zakazuje webhook (O1).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    /** PSP prihvata rok najviše 30 minuta unapred (5.4, korak 1), uz minut odstupanja satova. */
    private static final Duration MAX_TTL = Duration.ofMinutes(31);

    private final PaymentTransactionRepository transactions;
    private final MerchantRepository merchants;
    private final MerchantSubscriptionRepository subscriptions;
    private final AuditService audit;
    private final PspProperties props;

    public record InitResult(PaymentTransaction transaction, boolean created) {
    }

    // ------------------------------------------------------------------ API za prodavca

    /** Inicijalizacija je idempotentna po (prodavac, merchantOrderId) (O5). */
    @Transactional
    public InitResult init(String merchantCode, InitPaymentRequest request) {
        Merchant merchant = merchants.findByMerchantCode(merchantCode).orElseThrow(() -> ApiException.notFound("Prodavac"));

        var existing = transactions.findByMerchantAndMerchantOrderId(merchant, request.merchantOrderId());
        if (existing.isPresent()) {
            PaymentTransaction t = existing.get();
            if (t.getAmount() != request.amount() || !t.getCurrency().equals(request.currency())) {
                throw ApiException.conflict("ORDER_MISMATCH", "Nalog sa ovim ID-jem već postoji sa drugim iznosom ili valutom.");
            }
            return new InitResult(t, false);
        }

        Instant now = Instant.now();
        if (!request.expiresAt().isAfter(now) || request.expiresAt().isAfter(now.plus(MAX_TTL))) {
            throw ApiException.badRequest("INVALID_EXPIRES_AT", "Rok mora biti u budućnosti i najviše 30 minuta unapred.");
        }

        PaymentTransaction t = new PaymentTransaction();
        t.setMerchant(merchant);
        t.setMerchantOrderId(request.merchantOrderId());
        t.setMerchantTimestamp(request.merchantTimestamp());
        t.setAmount(request.amount());
        t.setCurrency(request.currency());
        t.setDescription(request.description());
        t.setExpiresAt(request.expiresAt());
        transactions.saveAndFlush(t);

        audit.log("API_CLIENT", merchantCode, "TRANSACTION_CREATED", "TRANSACTION", t.getId().toString(), "SUCCESS",
                Map.of("merchantOrderId", t.getMerchantOrderId(), "amount", t.getAmount(), "currency", t.getCurrency()));
        return new InitResult(t, true);
    }

    @Transactional(readOnly = true)
    public PaymentTransaction findForMerchant(String merchantCode, String merchantOrderId) {
        Merchant merchant = merchants.findByMerchantCode(merchantCode).orElseThrow(() -> ApiException.notFound("Prodavac"));
        return transactions.findByMerchantAndMerchantOrderId(merchant, merchantOrderId)
                .orElseThrow(() -> ApiException.notFound("Transakcija"));
    }

    /** Provera statusa po GLOBAL_TRANSACTION_ID (stavka 6b). */
    @Transactional(readOnly = true)
    public PaymentTransaction findForMerchantByGlobalId(String merchantCode, String globalTransactionId) {
        Merchant merchant = merchants.findByMerchantCode(merchantCode).orElseThrow(() -> ApiException.notFound("Prodavac"));
        return transactions.findFirstByMerchantAndGlobalTransactionId(merchant, globalTransactionId)
                .orElseThrow(() -> ApiException.notFound("Transakcija"));
    }

    @Transactional
    public void requestRefund(String merchantCode, String merchantOrderId) {
        PaymentTransaction t = findForMerchant(merchantCode, merchantOrderId);
        if (t.getRefundStatus() != null) {
            return;
        }
        if (t.getStatus() != TransactionStatus.SUCCESS) {
            throw ApiException.conflict("NOT_PAID", "Transakcija nije uspešno plaćena, pa nema šta da se vrati.");
        }
        startRefund(t, "MERCHANT_REQUEST", "API_CLIENT", merchantCode);
    }

    public String checkoutUrl(PaymentTransaction t) {
        return props.checkoutUrl() + "/" + t.getId();
    }

    // ------------------------------------------------------------------ rezultati plug-inova

    /**
     * POST /internal/results. Plug-in vidi samo transakcije svoje metode: za ostale je odgovor 404,
     * kao da ne postoje (ugovor plug-ina, „Autentifikacija i ovlašćenja”).
     */
    @Transactional
    public PaymentTransaction report(String pluginCode, PluginResult result) {
        if (result.externalId() == null || result.status() == null) {
            throw ApiException.badRequest("INVALID_RESULT", "Rezultat mora imati externalId i status.");
        }
        PaymentTransaction t = transactions.findByPaymentMethodCodeAndExternalId(pluginCode, result.externalId())
                .orElseThrow(() -> ApiException.notFound("Transakcija"));
        apply(t, result, "PLUGIN", pluginCode);
        return t;
    }

    /**
     * Tabela prelaza iz ugovora plug-ina. Rok se proverava po occurredAt, a ne po trenutku kada je
     * rezultat stigao, pa ishod ne zavisi od toga da li je prvi stigao callback ili rekoncilijacija (O8).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void apply(PaymentTransaction t, PluginResult r, String actorType, String actorId) {
        if (r.status() == null) {
            return;
        }
        if (t.getExternalId() == null && r.externalId() != null) {
            t.setExternalId(r.externalId());
        }
        switch (r.status()) {
            case PENDING -> { }
            case SUCCESS -> applySuccess(t, r, actorType, actorId);
            case FAILED -> {
                if (t.getStatus() == TransactionStatus.PENDING) {
                    finish(t, TransactionStatus.FAILED, r.failureReason() != null ? r.failureReason() : "DECLINED",
                            actorType, actorId);
                }
            }
            case EXPIRED -> {
                if (t.getStatus() == TransactionStatus.PENDING) {
                    finish(t, TransactionStatus.EXPIRED, null, actorType, actorId);
                }
            }
        }
    }

    private void applySuccess(PaymentTransaction t, PluginResult r, String actorType, String actorId) {
        if (r.globalTransactionId() == null || r.occurredAt() == null) {
            throw ApiException.badRequest("INVALID_RESULT", "Uspešan rezultat mora imati globalTransactionId i occurredAt.");
        }
        if (r.globalTransactionId().equals(t.getGlobalTransactionId())) {
            return;
        }
        if (t.getGlobalTransactionId() != null) {
            secondPayment(t, r, actorType, actorId);
            return;
        }
        boolean wrongAmount = t.getChargedAmount() != null && r.chargedAmount() != null
                && t.getChargedAmount().compareTo(r.chargedAmount()) != 0;
        recordPayment(t, r);
        if (t.getStatus() != TransactionStatus.PENDING) {
            startRefund(t, "LATE_PAYMENT", actorType, actorId);
        } else if (r.occurredAt().isAfter(t.getExpiresAt())) {
            finish(t, TransactionStatus.EXPIRED, null, actorType, actorId);
            startRefund(t, "LATE_PAYMENT", actorType, actorId);
        } else if (wrongAmount) {
            finish(t, TransactionStatus.FAILED, "WRONG_AMOUNT", actorType, actorId);
            startRefund(t, "WRONG_AMOUNT", actorType, actorId);
        } else {
            finish(t, TransactionStatus.SUCCESS, null, actorType, actorId);
        }
    }

    private static void recordPayment(PaymentTransaction t, PluginResult r) {
        t.setGlobalTransactionId(r.globalTransactionId());
        t.setOccurredAt(r.occurredAt());
        t.setChargedAmount(Objects.requireNonNullElse(r.chargedAmount(),
                Objects.requireNonNullElse(t.getChargedAmount(), BigInteger.valueOf(t.getAmount()))));
        t.setChargedCurrency(Objects.requireNonNullElse(r.chargedCurrency(),
                Objects.requireNonNullElse(t.getChargedCurrency(), t.getCurrency())));
        if (r.exchangeRate() != null) {
            t.setExchangeRate(r.exchangeRate());
        }
        if (r.methodData() != null) {
            t.setMethodData(r.methodData());
        }
    }

    private void startRefund(PaymentTransaction t, String reason, String actorType, String actorId) {
        t.setRefundStatus(RefundStatus.REQUESTED);
        t.setRefundNextAttemptAt(Instant.now());
        audit.refundRequested(actorType, actorId, t.getId().toString(), t.getGlobalTransactionId(), reason);
    }

    private void secondPayment(PaymentTransaction t, PluginResult r, String actorType, String actorId) {
        log.warn("Druga uplata {} za transakciju {} zahteva ručni povraćaj", r.globalTransactionId(), t.getId());
        audit.log(actorType, actorId, "REFUND_REQUIRED", "TRANSACTION", t.getId().toString(), "SUCCESS",
                Map.of("globalTransactionId", r.globalTransactionId(), "reason", "DUPLICATE"));
    }

    public static boolean hasNoPaymentAddress(PaymentTransaction t) {
        return t.getStatus() == TransactionStatus.CREATED
                || (t.getStatus() == TransactionStatus.PENDING && t.getRedirectUrl() == null);
    }

    /** Transakcija čiji način plaćanja nije izabran posle roka sama prelazi u EXPIRED. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean expireIfDue(PaymentTransaction t) {
        if (!hasNoPaymentAddress(t) || t.getExpiresAt().isAfter(Instant.now())) {
            return false;
        }
        finish(t, TransactionStatus.EXPIRED, null, "SYSTEM", "expiry");
        return true;
    }

    /** Konačan status i zakazivanje webhook-a u istoj transakciji baze (5.2, korak 1). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void finish(PaymentTransaction t, TransactionStatus to, String failureReason, String actorType, String actorId) {
        String from = t.getStatus().name();
        t.setStatus(to);
        t.setFailureReason(failureReason);
        t.setWebhookStatus(WebhookStatus.PENDING);
        t.setWebhookAttempts(0);
        t.setWebhookNextAttemptAt(Instant.now());
        audit.statusChanged(actorType, actorId, t.getId().toString(), from, to.name(), failureReason);
    }

    // ------------------------------------------------------------------ pomoćno

    /** Struktura Transakcija iz ugovora: sve što plug-in treba, pa ništa ne pamti između poziva. */
    public PluginTransaction toPlugin(PaymentTransaction t) {
        Map<String, String> settings = subscriptions
                .findByMerchantIdAndPaymentMethodCode(t.getMerchant().getId(), t.getPaymentMethod().getCode())
                .map(MerchantSubscription::getSettings)
                .orElse(Map.of());
        return new PluginTransaction(
                t.getId().toString(),
                t.getStatus().name(),
                t.getAmount(),
                t.getCurrency(),
                t.getDescription(),
                t.getExpiresAt(),
                t.getStan(),
                t.getPspTimestamp(),
                t.getExternalId(),
                t.getGlobalTransactionId(),
                t.getChargedAmount(),
                t.getChargedCurrency(),
                t.getMethodData() == null ? null : new HashMap<>(t.getMethodData()),
                settings == null ? Map.of() : settings);
    }

    /** Adresa prodavca za konačan status (3.3); dok status nije konačan, null. */
    public static String merchantUrl(PaymentTransaction t) {
        Merchant m = t.getMerchant();
        String url = switch (t.getStatus()) {
            case SUCCESS -> m.getSuccessUrl();
            case FAILED, EXPIRED -> m.getFailedUrl();
            case ERROR -> m.getErrorUrl();
            default -> null;
        };
        return url == null ? null : withOrderId(url, t);
    }

    public static String errorUrl(PaymentTransaction t) {
        return withOrderId(t.getMerchant().getErrorUrl(), t);
    }

    /** PSP dodaje samo merchantOrderId; prodavac ga ne smatra dokazom ničega (O2). */
    private static String withOrderId(String url, PaymentTransaction t) {
        return url + (url.contains("?") ? "&" : "?") + "merchantOrderId="
                + URLEncoder.encode(t.getMerchantOrderId(), StandardCharsets.UTF_8);
    }

    public static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "METHOD_UNAVAILABLE",
                "Način plaćanja trenutno nije dostupan. Pokušajte ponovo.");
    }
}
