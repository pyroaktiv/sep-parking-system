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
import rs.ftn.sep.plugin.api.RefundResponse;
import rs.ftn.sep.psp.client.PluginCallException;
import rs.ftn.sep.psp.client.PluginClient;
import rs.ftn.sep.psp.model.PaymentMethod;
import rs.ftn.sep.psp.model.PaymentTransaction;
import rs.ftn.sep.psp.model.RefundStatus;
import rs.ftn.sep.psp.repository.PaymentTransactionRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private static final int MAX_PARALLEL = 20;
    private static final Duration RETRY = Duration.ofSeconds(30);

    private final PaymentTransactionRepository transactions;
    private final PaymentService payments;
    private final PluginClient pluginClient;
    private final KeyService keys;
    private final AuditService audit;
    private final TransactionTemplate tx;
    private final WorkerSlots slots = new WorkerSlots(MAX_PARALLEL);

    @Scheduled(fixedDelay = 1_000, initialDelay = 10_000)
    public void refundDue() {
        int free = slots.free();
        if (free == 0) {
            return;
        }
        List<UUID> due = tx.execute(s -> {
            Instant now = Instant.now();
            List<PaymentTransaction> locked = transactions.lockDueRefunds(now, free);
            locked.forEach(t -> t.setRefundNextAttemptAt(now.plus(RETRY)));
            return locked.stream().map(PaymentTransaction::getId).toList();
        });
        due.forEach(id -> slots.run(() -> refund(id)));
    }

    private void refund(UUID id) {
        PaymentTransaction t = transactions.findById(id).orElseThrow();
        PaymentMethod method = t.getPaymentMethod();
        RefundResponse response;
        try {
            response = pluginClient.refund(method.getBaseUrl(), method.getCode(), keys.pluginKey(method), payments.toPlugin(t));
        } catch (PluginCallException e) {
            log.warn("Povraćaj za transakciju {} nije potvrđen, novi pokušaj za {}: {}", id, RETRY, e.getMessage());
            return;
        }
        if (response == null || response.status() == null || response.status() == RefundResponse.Status.PENDING) {
            return;
        }
        record(id, response);
    }

    private void record(UUID id, RefundResponse response) {
        boolean completed = response.status() == RefundResponse.Status.COMPLETED;
        try {
            tx.executeWithoutResult(s -> {
                PaymentTransaction t = transactions.findById(id).orElseThrow();
                if (t.getRefundStatus() != RefundStatus.REQUESTED) {
                    return;
                }
                t.setRefundStatus(completed ? RefundStatus.COMPLETED : RefundStatus.FAILED);
                t.setRefundNextAttemptAt(null);
                t.setExternalRefundId(response.externalRefundId());
                audit.refundFinished(id.toString(), completed, response.externalRefundId());
            });
            log.info("Povraćaj za transakciju {}: {}", id, response.status());
        } catch (OptimisticLockingFailureException e) {
            log.debug("Transakcija {} je u međuvremenu izmenjena; povraćaj se beleži u sledećem krugu", id);
        }
    }
}
