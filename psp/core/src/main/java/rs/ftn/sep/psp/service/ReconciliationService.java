package rs.ftn.sep.psp.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.psp.client.PluginCallException;
import rs.ftn.sep.psp.client.PluginClient;
import rs.ftn.sep.psp.exception.ApiException;
import rs.ftn.sep.psp.model.PaymentMethod;
import rs.ftn.sep.psp.model.PaymentTransaction;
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

    private static final int MAX_PARALLEL = 20;
    private static final int EXPIRY_BATCH = 100;
    private static final Duration FIRST_CHECK = Duration.ofMinutes(1);
    private static final Duration CHECK_INTERVAL = Duration.ofSeconds(30);

    private final PaymentTransactionRepository transactions;
    private final PaymentService payments;
    private final PluginClient pluginClient;
    private final KeyService keys;
    private final TransactionTemplate tx;
    private final WorkerSlots slots = new WorkerSlots(MAX_PARALLEL);

    static Instant firstCheck(Instant expiresAt) {
        Instant usual = Instant.now().plus(FIRST_CHECK);
        return expiresAt.isBefore(usual) ? expiresAt : usual;
    }

    @Scheduled(fixedDelay = 1_000, initialDelay = 10_000)
    public void expireWithoutAddress() {
        tx.executeWithoutResult(s ->
                transactions.lockExpiredWithoutAddress(Instant.now(), EXPIRY_BATCH).forEach(payments::expireIfDue));
    }

    @Scheduled(fixedDelay = 1_000, initialDelay = 10_000)
    public void checkDue() {
        int free = slots.free();
        if (free == 0) {
            return;
        }
        List<UUID> due = tx.execute(s -> {
            Instant now = Instant.now();
            List<PaymentTransaction> locked = transactions.lockDueChecks(now, free);
            locked.forEach(t -> t.setNextCheckAt(now.plus(CHECK_INTERVAL)));
            return locked.stream().map(PaymentTransaction::getId).toList();
        });
        due.forEach(id -> slots.run(() -> check(id)));
    }

    private void check(UUID id) {
        try {
            PaymentTransaction t = load(id);
            PaymentMethod method = t.getPaymentMethod();
            PluginResult result = pluginClient.status(method.getBaseUrl(), method.getCode(), keys.pluginKey(method),
                    payments.toPlugin(t));
            tx.executeWithoutResult(s -> payments.apply(load(id), result, "SYSTEM", "reconciliation"));
        } catch (PluginCallException | OptimisticLockingFailureException | ApiException e) {
            log.warn("Rekoncilijacija transakcije {} nije uspela: {}", id, e.getMessage());
        }
    }

    private PaymentTransaction load(UUID id) {
        return transactions.findById(id).orElseThrow();
    }
}
