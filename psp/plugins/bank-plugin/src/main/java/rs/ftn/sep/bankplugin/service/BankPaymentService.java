package rs.ftn.sep.bankplugin.service;

import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import rs.ftn.sep.bankplugin.client.BankClient;
import rs.ftn.sep.bankplugin.dto.BankCreateRequest;
import rs.ftn.sep.bankplugin.dto.BankCreated;
import rs.ftn.sep.bankplugin.dto.BankStatus;
import rs.ftn.sep.bankplugin.exception.PluginException;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginResultStatus;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.plugin.api.RefundResponse;
import rs.ftn.sep.plugin.api.StartPaymentResponse;

@Service
public class BankPaymentService {

    public static final String MERCHANT_SETTING = "bankMerchantId";

    private static final Duration SIGNATURE_WINDOW = Duration.ofMinutes(5);

    private final BankClient bank;

    public BankPaymentService(BankClient bank) {
        this.bank = bank;
    }

    public StartPaymentResponse start(String method, PluginTransaction tx) {
        String merchantId = merchantId(tx);
        if (tx.stan() == null || tx.pspTimestamp() == null || tx.expiresAt() == null) {
            throw new PluginException(HttpStatus.valueOf(422), "MISSING_TRANSACTION_DATA");
        }
        BankCreated created = bank.create(new BankCreateRequest(merchantId, method, tx.amount(), tx.currency(),
                tx.stan(), tx.pspTimestamp(), tx.expiresAt()));
        return new StartPaymentResponse(created.paymentUrl(), created.paymentId(), created.expiresAt(), null, null, null);
    }

    public PluginResult status(PluginTransaction tx) {
        Optional<BankStatus> found = tx.externalId() != null
                ? bank.statusById(tx.externalId())
                : bank.statusByStan(merchantId(tx), tx.stan(), tx.pspTimestamp());

        if (found.isEmpty()) {
            boolean cannotArriveAnymore = tx.expiresAt() != null
                    && Instant.now().isAfter(tx.expiresAt().plus(SIGNATURE_WINDOW));
            PluginResultStatus status = cannotArriveAnymore ? PluginResultStatus.EXPIRED : PluginResultStatus.PENDING;
            return new PluginResult(tx.externalId(), status, null, null, null, null, null, null, null);
        }
        return toResult(found.get());
    }

    public RefundResponse refund(PluginTransaction tx) {
        return Optional.ofNullable(tx.externalId())
                .flatMap(bank::refund)
                .map(refund -> new RefundResponse(RefundResponse.Status.COMPLETED, refund.refundId()))
                .orElseGet(() -> new RefundResponse(RefundResponse.Status.FAILED, null));
    }

    public Optional<PluginResult> fromCallback(BankStatus status) {
        PluginResult result = toResult(status);
        return result.status() == PluginResultStatus.PENDING ? Optional.empty() : Optional.of(result);
    }

    public static PluginResult toResult(BankStatus s) {
        PluginResultStatus status = switch (s.status() == null ? "" : s.status()) {
            case "SUCCESS" -> PluginResultStatus.SUCCESS;
            case "FAILED" -> PluginResultStatus.FAILED;
            case "EXPIRED" -> PluginResultStatus.EXPIRED;
            default -> PluginResultStatus.PENDING;
        };
        boolean success = status == PluginResultStatus.SUCCESS;
        return new PluginResult(
                s.paymentId(),
                status,
                success ? s.globalTransactionId() : null,
                success ? s.acquirerTimestamp() : null,
                success && s.chargedAmount() != null ? BigInteger.valueOf(s.chargedAmount()) : null,
                success ? s.chargedCurrency() : null,
                success ? s.exchangeRate() : null,
                null,
                status == PluginResultStatus.FAILED ? s.failureReason() : null);
    }

    private static String merchantId(PluginTransaction tx) {
        String merchantId = tx.settings() == null ? null : tx.settings().get(MERCHANT_SETTING);
        if (merchantId == null || merchantId.isBlank()) {
            throw new PluginException(HttpStatus.valueOf(422), "MISSING_BANK_MERCHANT_ID");
        }
        return merchantId;
    }
}
