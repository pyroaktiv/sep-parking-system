package rs.ftn.sep.cryptoplugin.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import rs.ftn.sep.cryptoplugin.client.CoreClient;
import rs.ftn.sep.cryptoplugin.client.EtherscanClient;
import rs.ftn.sep.cryptoplugin.config.PluginProperties;
import rs.ftn.sep.cryptoplugin.dto.EthTransaction;
import rs.ftn.sep.cryptoplugin.dto.PaymentView;
import rs.ftn.sep.cryptoplugin.exception.PluginException;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginResultStatus;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.plugin.api.StartPaymentResponse;

@Service
@RequiredArgsConstructor
public class CryptoPaymentService {

    public static final String WALLET_SETTING = "walletAddress";

    private static final String ETH = "ETH";
    private static final int REQUIRED_CONFIRMATIONS = 3;
    private static final Duration PAY_BUTTON_MARGIN = Duration.ofMinutes(2);
    private static final Duration EXPIRY_GRACE = Duration.ofMinutes(5);

    private final PluginProperties props;
    private final ExchangeRateService exchangeRates;
    private final EtherscanClient etherscan;
    private final CoreClient core;

    public StartPaymentResponse start(PluginTransaction tx) {
        wallet(tx);
        ExchangeRateService.Conversion price = exchangeRates.toWei(tx.amount(), tx.currency());
        return new StartPaymentResponse(props.publicUrl() + "/pay.html?id=" + tx.transactionId(), tx.transactionId(),
                tx.expiresAt(), price.wei(), ETH, price.rate());
    }

    public PluginResult status(PluginTransaction tx) {
        Optional<EthTransaction> payment = findPayment(tx);
        if (payment.isEmpty()) {
            boolean expired = Instant.now().isAfter(tx.expiresAt().plus(EXPIRY_GRACE));
            return result(tx, expired ? PluginResultStatus.EXPIRED : PluginResultStatus.PENDING, null);
        }
        EthTransaction paid = payment.get();
        if (paid.confirmations() < REQUIRED_CONFIRMATIONS) {
            return result(tx, PluginResultStatus.PENDING, null);
        }
        return new PluginResult(tx.transactionId(), PluginResultStatus.SUCCESS, paid.hash(),
                Instant.ofEpochSecond(paid.timeStamp()), paid.value(), ETH, null, null, null);
    }

    public PaymentView view(String id) {
        PluginTransaction tx = core.transaction(id);
        return view(tx, !isPending(tx));
    }

    public PaymentView check(String id) {
        PluginTransaction tx = core.transaction(id);
        return isPending(tx) ? report(tx, status(tx)) : view(tx, true);
    }

    public PaymentView cancel(String id) {
        PluginTransaction tx = core.transaction(id);
        return isPending(tx) ? report(tx, result(tx, PluginResultStatus.FAILED, "CANCELLED")) : view(tx, true);
    }

    private PaymentView report(PluginTransaction tx, PluginResult result) {
        if (result.status() == PluginResultStatus.PENDING) {
            return view(tx, false);
        }
        core.report(result);
        return view(tx, true);
    }

    private PaymentView view(PluginTransaction tx, boolean finished) {
        return new PaymentView(tx.description(), tx.amount(), tx.currency(), tx.chargedAmount(), wallet(tx),
                tag(tx), tx.expiresAt().minus(PAY_BUTTON_MARGIN),
                finished ? props.returnUrl() + "?paymentId=" + tx.transactionId() : null);
    }

    private Optional<EthTransaction> findPayment(PluginTransaction tx) {
        String wallet = wallet(tx);
        String tag = tag(tx);
        return etherscan.transactions(wallet).stream()
                .filter(t -> wallet.equalsIgnoreCase(t.to()) && tag.equalsIgnoreCase(t.input()) && t.isError() == 0)
                .min(Comparator.comparingLong(EthTransaction::timeStamp));
    }

    private static boolean isPending(PluginTransaction tx) {
        return PluginResultStatus.PENDING.name().equals(tx.status());
    }

    private static PluginResult result(PluginTransaction tx, PluginResultStatus status, String failureReason) {
        return new PluginResult(tx.transactionId(), status, null, null, null, null, null, null, failureReason);
    }

    private static String tag(PluginTransaction tx) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(tx.transactionId().getBytes(StandardCharsets.UTF_8));
            return "0x" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String wallet(PluginTransaction tx) {
        String wallet = tx.settings() == null ? null : tx.settings().get(WALLET_SETTING);
        if (wallet == null || !wallet.matches("0x[0-9a-fA-F]{40}")) {
            throw new PluginException(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_WALLET_ADDRESS");
        }
        return wallet;
    }
}
