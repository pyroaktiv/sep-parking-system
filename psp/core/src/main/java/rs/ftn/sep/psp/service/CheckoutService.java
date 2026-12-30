package rs.ftn.sep.psp.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import rs.ftn.sep.plugin.api.StartPaymentResponse;
import rs.ftn.sep.psp.client.PluginCallException;
import rs.ftn.sep.psp.client.PluginClient;
import rs.ftn.sep.psp.dto.CheckoutView;
import rs.ftn.sep.psp.dto.RedirectResponse;
import rs.ftn.sep.psp.dto.ReturnView;
import rs.ftn.sep.psp.exception.ApiException;
import rs.ftn.sep.psp.model.MerchantSubscription;
import rs.ftn.sep.psp.model.PaymentMethod;
import rs.ftn.sep.psp.model.PaymentTransaction;
import rs.ftn.sep.psp.model.TransactionStatus;
import rs.ftn.sep.psp.repository.MerchantSubscriptionRepository;
import rs.ftn.sep.psp.repository.PaymentMethodRepository;
import rs.ftn.sep.psp.repository.PaymentTransactionRepository;

/**
 * Checkout stranica (3.3). Checkout ne zna ništa o pojedinačnim načinima plaćanja: dugmad su iz
 * registra plug-inova, a kupca šalje na adresu koju vrati plug-in. Pozivi plug-ina idu van
 * transakcije baze, pa spor plug-in ne drži zaključane redove.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckoutService {

    private final PaymentTransactionRepository transactions;
    private final MerchantSubscriptionRepository subscriptions;
    private final PaymentMethodRepository methods;
    private final PaymentService payments;
    private final PluginClient pluginClient;
    private final KeyService keys;
    private final StanGenerator stanGenerator;
    private final AuditService audit;
    private final TransactionTemplate tx;

    public CheckoutView view(UUID id) {
        PaymentTransaction t = tx.execute(s -> {
            PaymentTransaction found = load(id);
            payments.expireIfDue(found);
            return found;
        });
        List<CheckoutView.Method> offered = t.getStatus() != TransactionStatus.CREATED ? List.of()
                : subscriptions.findByMerchantIdAndActiveTrueAndPaymentMethodActiveTrueOrderByPaymentMethodCode(t.getMerchant().getId())
                        .stream()
                        .map(MerchantSubscription::getPaymentMethod)
                        .map(m -> new CheckoutView.Method(m.getCode(), m.getName(), m.getLogo() != null || m.getLogoUrl() != null))
                        .toList();
        return new CheckoutView(
                t.getId(),
                t.getMerchant().getName(),
                t.getDescription(),
                t.getAmount(),
                t.getCurrency(),
                t.getExpiresAt(),
                t.getStatus().name(),
                t.getPaymentMethod() == null ? null : t.getPaymentMethod().getCode(),
                t.getStatus() == TransactionStatus.PENDING ? t.getRedirectUrl() : null,
                PaymentService.merchantUrl(t),
                offered);
    }

    /**
     * Izbor načina plaćanja je konačan (O7). Ako plug-in nije odgovorio, transakcija ostaje PENDING bez
     * adrese, a ponovni izbor iste metode šalje isti zahtev (plug-in je idempotentan po STAN-u).
     */
    public RedirectResponse choose(UUID id, String code) {
        PaymentTransaction t = tx.execute(s -> bind(id, code));
        if (t.getStatus().isFinal()) {
            return new RedirectResponse(PaymentService.merchantUrl(t));
        }
        if (t.getRedirectUrl() != null) {
            return new RedirectResponse(t.getRedirectUrl());
        }
        return startPayment(t);
    }

    /** „Odustani” postoji dok način plaćanja nije izabran; posle toga kupac odustaje kod spoljnog sistema. */
    public RedirectResponse cancel(UUID id) {
        PaymentTransaction t = tx.execute(s -> {
            PaymentTransaction found = load(id);
            if (!payments.expireIfDue(found) && PaymentService.hasNoPaymentAddress(found)) {
                payments.finish(found, TransactionStatus.FAILED, "CANCELLED", "CUSTOMER", null);
            }
            return found;
        });
        if (t.getStatus() == TransactionStatus.PENDING) {
            throw ApiException.conflict("METHOD_ALREADY_CHOSEN", "Način plaćanja je već izabran.");
        }
        return new RedirectResponse(PaymentService.merchantUrl(t));
    }

    /** Povratak sa banke (…/checkout/povratak?paymentId=…): stranica ne veruje povratku, nego čita status. */
    public ReturnView returnView(String paymentId) {
        PaymentTransaction t = transactions.findFirstByExternalId(paymentId)
                .orElseThrow(() -> ApiException.notFound("Transakcija"));
        return new ReturnView(t.getId(), t.getStatus().name(), PaymentService.merchantUrl(t), PaymentService.errorUrl(t));
    }

    /** Logo se preuzima sa plug-ina jednom i čuva u registru, pa checkout ne zavisi od dostupnosti plug-ina. */
    public ResponseEntity<byte[]> logo(String code) {
        PaymentMethod method = methods.findByCode(code).orElseThrow(() -> ApiException.notFound("Način plaćanja"));
        if (method.getLogo() == null) {
            if (method.getLogoUrl() == null) {
                throw ApiException.notFound("Logo");
            }
            try {
                ResponseEntity<byte[]> fetched = pluginClient.logo(method.getLogoUrl());
                String type = fetched.getHeaders().getContentType() == null ? "image/svg+xml"
                        : fetched.getHeaders().getContentType().toString();
                tx.executeWithoutResult(s -> {
                    PaymentMethod m = methods.findById(method.getId()).orElseThrow();
                    m.setLogo(fetched.getBody());
                    m.setLogoContentType(type);
                });
                method.setLogo(fetched.getBody());
                method.setLogoContentType(type);
            } catch (PluginCallException e) {
                throw ApiException.notFound("Logo");
            }
        }
        return ResponseEntity.ok()
                .header("Content-Type", method.getLogoContentType())
                .header("Cache-Control", "public, max-age=3600")
                .body(method.getLogo());
    }

    // ------------------------------------------------------------------ koraci izbora metode

    private PaymentTransaction bind(UUID id, String code) {
        PaymentTransaction t = load(id);
        if (payments.expireIfDue(t) || t.getStatus().isFinal()) {
            return t;
        }
        if (t.getStatus() == TransactionStatus.PENDING) {
            if (!t.getPaymentMethod().getCode().equals(code)) {
                throw ApiException.conflict("METHOD_ALREADY_CHOSEN", "Način plaćanja je već izabran.");
            }
            return t;
        }
        MerchantSubscription subscription = subscriptions.findByMerchantIdAndPaymentMethodCode(t.getMerchant().getId(), code)
                .filter(s -> s.isActive() && s.getPaymentMethod().isActive())
                .orElseThrow(() -> ApiException.badRequest("METHOD_NOT_AVAILABLE", "Ovaj način plaćanja nije dostupan."));

        // STAN i PSP_TIMESTAMP postoje pre poziva banke, pa provera statusa radi i kada se odgovor izgubi (Tabela 2).
        t.setPaymentMethod(subscription.getPaymentMethod());
        t.setStan(stanGenerator.next());
        t.setPspTimestamp(Instant.now().truncatedTo(ChronoUnit.SECONDS));
        t.setStatus(TransactionStatus.PENDING);
        t.setNextCheckAt(ReconciliationService.firstCheck(t.getExpiresAt()));
        audit.statusChanged("CUSTOMER", null, t.getId().toString(), TransactionStatus.CREATED.name(),
                TransactionStatus.PENDING.name(), code);
        return t;
    }

    private RedirectResponse startPayment(PaymentTransaction t) {
        PaymentMethod method = t.getPaymentMethod();
        StartPaymentResponse response;
        try {
            response = pluginClient.start(method.getBaseUrl(), method.getCode(), keys.pluginKey(method), payments.toPlugin(t));
            if (response == null || response.externalId() == null || response.redirectUrl() == null
                    || (response.expiresAt() != null && response.expiresAt().isAfter(t.getExpiresAt()))) {
                throw new PluginCallException(true, "Neispravan odgovor plug-ina");
            }
        } catch (PluginCallException e) {
            if (!e.isRejected()) {
                throw PaymentService.unavailable();
            }
            // Spoljni sistem je odbio zahtev (npr. nepoznat prodavac u banci): ERROR i webhook prodavcu.
            PaymentTransaction failed = tx.execute(s -> {
                PaymentTransaction found = load(t.getId());
                if (found.getStatus() == TransactionStatus.PENDING && found.getRedirectUrl() == null) {
                    payments.finish(found, TransactionStatus.ERROR, null, "PLUGIN", method.getCode());
                }
                return found;
            });
            return new RedirectResponse(PaymentService.merchantUrl(failed));
        }

        PaymentTransaction saved = tx.execute(s -> {
            PaymentTransaction found = load(t.getId());
            if (found.getStatus() == TransactionStatus.PENDING && found.getRedirectUrl() == null) {
                found.setRedirectUrl(response.redirectUrl());
                if (found.getExternalId() == null) {
                    found.setExternalId(response.externalId());
                }
                if (response.chargedAmount() != null) {
                    found.setChargedAmount(response.chargedAmount());
                    found.setChargedCurrency(response.chargedCurrency());
                    found.setExchangeRate(response.exchangeRate());
                }
            }
            return found;
        });
        return new RedirectResponse(saved.getStatus().isFinal() ? PaymentService.merchantUrl(saved) : saved.getRedirectUrl());
    }

    private PaymentTransaction load(UUID id) {
        return transactions.findById(id).orElseThrow(() -> ApiException.notFound("Transakcija"));
    }
}
