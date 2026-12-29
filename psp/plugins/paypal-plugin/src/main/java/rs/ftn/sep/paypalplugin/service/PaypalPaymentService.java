package rs.ftn.sep.paypalplugin.service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import rs.ftn.sep.paypalplugin.client.CoreClient;
import rs.ftn.sep.paypalplugin.client.PaypalClient;
import rs.ftn.sep.paypalplugin.config.PluginProperties;
import rs.ftn.sep.paypalplugin.dto.PaypalOrder;
import rs.ftn.sep.paypalplugin.dto.PaypalOrder.Capture;
import rs.ftn.sep.paypalplugin.dto.RefundResponse;
import rs.ftn.sep.paypalplugin.exception.PluginException;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginResultStatus;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.plugin.api.StartPaymentResponse;

/**
 * Plaćanje preko PayPal-a. Kupac porudžbinu samo odobri, a novac prenosi tek naš poziv capture, i to
 * samo pre roka: posle roka se stanje porudžbine samo čita, pa novac ostaje kod kupca.
 */
@Service
@RequiredArgsConstructor
public class PaypalPaymentService {

    public static final String MERCHANT_SETTING = "paypalMerchantId";

    /** Capture poslat u poslednjoj sekundi mora da se završi pre nego što se javi istek. */
    private static final Duration EXPIRY_GRACE = Duration.ofMinutes(1);
    private static final int MAX_DESCRIPTION = 127;

    private final PluginProperties props;
    private final ExchangeRateService exchangeRates;
    private final PaypalClient paypal;
    private final CoreClient core;

    // ------------------------------------------------------------------ pozivi psp-core-a

    /** Isti PayPal-Request-Id (ID transakcije) vraća postojeću porudžbinu, pa je poziv idempotentan. */
    public StartPaymentResponse start(PluginTransaction tx) {
        String merchantId = merchantId(tx);
        ExchangeRateService.Conversion price = exchangeRates.toEur(tx.amount(), tx.currency());
        PaypalOrder order = paypal.createOrder(tx.transactionId(), Map.of(
                "intent", "CAPTURE",
                "purchase_units", List.of(Map.of(
                        "custom_id", tx.transactionId(),
                        "description", description(tx),
                        "payee", Map.of("merchant_id", merchantId),
                        "amount", Map.of("currency_code", ExchangeRateService.EUR, "value", price.eur().toPlainString()))),
                "payment_source", Map.of("paypal", Map.of("experience_context", Map.of(
                        "user_action", "PAY_NOW",
                        "shipping_preference", "NO_SHIPPING",
                        "return_url", props.publicUrl() + "/return",
                        "cancel_url", props.publicUrl() + "/cancel")))));
        String approvalUrl = order.approvalUrl()
                .orElseThrow(() -> new PluginException(HttpStatus.SERVICE_UNAVAILABLE, "PAYPAL_UNAVAILABLE"));
        return new StartPaymentResponse(approvalUrl, order.id(), tx.expiresAt(),
                minorUnits(price.eur()), ExchangeRateService.EUR,
                price.rate());
    }

    /** Ako je kupac odobrio plaćanje i zatvorio tab, naplaćuje ga ovaj poziv, iz rekoncilijacije. */
    public PluginResult status(PluginTransaction tx) {
        Optional<PaypalOrder> order = tx.externalId() == null ? Optional.empty() : paypal.order(tx.externalId());
        if (order.isEmpty()) {
            return notPaid(tx);
        }
        boolean chargeable = order.get().capture().isEmpty() && PaypalOrder.APPROVED.equals(order.get().status())
                && Instant.now().isBefore(tx.expiresAt());
        return chargeable ? charge(tx) : result(tx, order.get());
    }

    /**
     * Vraća celu naplatu. Dvostruki povraćaj sprečavaju isti PayPal-Request-Id i to što PayPal ne
     * dozvoljava da se vrati više nego što je naplaćeno.
     */
    public RefundResponse refund(PluginTransaction tx) {
        Optional<PaypalOrder> order = tx.externalId() == null ? Optional.empty() : paypal.order(tx.externalId());
        Optional<Capture> capture = order.flatMap(PaypalOrder::capture);
        if (capture.isEmpty()) {
            return new RefundResponse(RefundResponse.Status.FAILED, null);
        }
        if ("REFUNDED".equals(capture.get().status())) {
            return new RefundResponse(RefundResponse.Status.COMPLETED,
                    order.get().refund().map(PaypalOrder.Refund::id).orElse(null));
        }
        try {
            PaypalOrder.Refund refund = paypal.refundCapture(requestId("refund", tx), capture.get().id());
            return new RefundResponse(switch (refund.status()) {
                case "COMPLETED" -> RefundResponse.Status.COMPLETED;
                case "PENDING" -> RefundResponse.Status.PENDING;
                default -> RefundResponse.Status.FAILED;
            }, refund.id());
        } catch (PluginException e) {
            if (isRejected(e)) {
                return new RefundResponse(RefundResponse.Status.FAILED, null);
            }
            throw e;
        }
    }

    // ------------------------------------------------------------------ povratak kupca sa PayPal-a

    public void customerReturned(String orderId) {
        PluginTransaction tx = core.transaction(orderId);
        if (isPending(tx)) {
            report(status(tx));
        }
    }

    /** Odustajanje važi samo ako novac još nije prenet, npr. iz drugog taba. */
    public void customerCancelled(String orderId) {
        PluginTransaction tx = core.transaction(orderId);
        if (!isPending(tx)) {
            return;
        }
        boolean captured = paypal.order(orderId).flatMap(PaypalOrder::capture).isPresent();
        report(captured ? status(tx) : result(tx, PluginResultStatus.FAILED, "CANCELLED"));
    }

    private void report(PluginResult result) {
        if (result.status() != PluginResultStatus.PENDING) {
            core.report(result);
        }
    }

    // ------------------------------------------------------------------ naplata i njen ishod

    private PluginResult charge(PluginTransaction tx) {
        try {
            return result(tx, paypal.captureOrder(requestId("capture", tx), tx.externalId()));
        } catch (PluginException e) {
            if (!isRejected(e)) {
                throw e;
            }
            // Odbijeno ili zato što nema novca, ili zato što je drugi zahtev već naplatio: odlučuje stanje porudžbine.
            Optional<PaypalOrder> order = paypal.order(tx.externalId());
            return order.flatMap(PaypalOrder::capture).isPresent() ? result(tx, order.get())
                    : result(tx, PluginResultStatus.FAILED, "DECLINED");
        }
    }

    /** O novcu govori status naplate, a ne porudžbine: porudžbina je COMPLETED i kada je naplata na čekanju. */
    private static PluginResult result(PluginTransaction tx, PaypalOrder order) {
        if (order.capture().isEmpty()) {
            return notPaid(tx);
        }
        Capture capture = order.capture().get();
        return switch (capture.status()) {
            case "COMPLETED", "PARTIALLY_REFUNDED", "REFUNDED" -> new PluginResult(tx.externalId(),
                    PluginResultStatus.SUCCESS, capture.id(), capture.createTime(),
                    minorUnits(capture.amount().value()), capture.amount().currencyCode(), null, null, null);
            case "DECLINED", "FAILED" -> result(tx, PluginResultStatus.FAILED, "DECLINED");
            default -> result(tx, PluginResultStatus.PENDING, null);
        };
    }

    private static BigInteger minorUnits(BigDecimal eur) {
        return eur.movePointRight(ExchangeRateService.EUR_DIGITS).toBigIntegerExact();
    }

    private static PluginResult notPaid(PluginTransaction tx) {
        boolean expired = Instant.now().isAfter(tx.expiresAt().plus(EXPIRY_GRACE));
        return result(tx, expired ? PluginResultStatus.EXPIRED : PluginResultStatus.PENDING, null);
    }

    private static PluginResult result(PluginTransaction tx, PluginResultStatus status, String failureReason) {
        return new PluginResult(tx.externalId(), status, null, null, null, null, null, null, failureReason);
    }

    // ------------------------------------------------------------------ pomoćno

    private static boolean isPending(PluginTransaction tx) {
        return PluginResultStatus.PENDING.name().equals(tx.status());
    }

    private static boolean isRejected(PluginException e) {
        return e.getStatus() == HttpStatus.UNPROCESSABLE_CONTENT;
    }

    /** Uvek isti za istu transakciju i operaciju, i kraći od 38 znakova koliko PayPal preporučuje. */
    private static String requestId(String operation, PluginTransaction tx) {
        return UUID.nameUUIDFromBytes((operation + ":" + tx.transactionId()).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static String description(PluginTransaction tx) {
        String text = tx.description() == null || tx.description().isBlank() ? tx.transactionId() : tx.description();
        return text.length() > MAX_DESCRIPTION ? text.substring(0, MAX_DESCRIPTION) : text;
    }

    private static String merchantId(PluginTransaction tx) {
        String id = tx.settings() == null ? null : tx.settings().get(MERCHANT_SETTING);
        if (id == null || !id.matches("[A-Z0-9]{13}")) {
            throw new PluginException(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_PAYPAL_MERCHANT_ID");
        }
        return id;
    }
}
