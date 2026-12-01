package rs.ftn.sep.psp.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.psp.client.PluginCallException;
import rs.ftn.sep.psp.client.PluginClient;
import rs.ftn.sep.psp.exception.ApiException;
import rs.ftn.sep.psp.model.PaymentMethod;
import rs.ftn.sep.psp.model.PaymentTransaction;
import rs.ftn.sep.psp.model.TransactionStatus;
import rs.ftn.sep.psp.repository.PaymentTransactionRepository;

/**
 * Rekoncilijacija na strani PSP-a (5.2, tačka 7): transakcije u toku kojima je prošao rok ili predugo
 * čekaju proveravaju se preko plug-ina kod spoljnog sistema. To je mehanizam koji specifikacija traži za
 * QR, a pokriva i izgubljen callback i istek. Rezultat se obrađuje isto kao prijava plug-ina.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReconciliationService {

    private static final Duration STALE = Duration.ofMinutes(1);
    private static final int BATCH = 50;

    private final PaymentTransactionRepository transactions;
    private final PaymentService payments;
    private final PluginClient pluginClient;
    private final KeyService keys;
    private final TransactionTemplate tx;

    @Scheduled(fixedDelay = 30_000, initialDelay = 20_000)
    public void reconcile() {
        Instant now = Instant.now();
        for (PaymentTransaction t : transactions.findByStatusAndExpiresAtBefore(TransactionStatus.CREATED, now, Limit.of(BATCH))) {
            safely(t, () -> tx.executeWithoutResult(s -> payments.expireIfDue(load(t))));
        }
        for (PaymentTransaction t : transactions.findPendingToCheck(now, now.minus(STALE), Limit.of(BATCH))) {
            safely(t, () -> check(t));
        }
    }

    private void check(PaymentTransaction t) {
        PaymentMethod method = t.getPaymentMethod();
        List<PluginResult> results = pluginClient.status(method.getBaseUrl(), method.getCode(), keys.pluginKey(method),
                payments.toPlugin(t));
        tx.executeWithoutResult(s -> {
            PaymentTransaction current = load(t);
            results.forEach(r -> payments.apply(current, r, "SYSTEM", "reconciliation"));
        });
    }

    private PaymentTransaction load(PaymentTransaction t) {
        return transactions.findById(t.getId()).orElseThrow();
    }

    private static void safely(PaymentTransaction t, Runnable step) {
        try {
            step.run();
        } catch (PluginCallException | OptimisticLockingFailureException | ApiException e) {
            log.warn("Rekoncilijacija transakcije {} nije uspela: {}", t.getId(), e.getMessage());
        }
    }
}
