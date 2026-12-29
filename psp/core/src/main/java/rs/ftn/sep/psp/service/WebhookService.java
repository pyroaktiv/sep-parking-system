package rs.ftn.sep.psp.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import rs.ftn.sep.psp.client.WebhookClient;
import rs.ftn.sep.psp.dto.PaymentStatusMessage;
import rs.ftn.sep.psp.model.Merchant;
import rs.ftn.sep.psp.model.PaymentTransaction;
import rs.ftn.sep.psp.model.WebhookStatus;
import rs.ftn.sep.psp.repository.PaymentTransactionRepository;

/**
 * Pouzdana isporuka webhook-a (O1, 5.2): status isporuke je na transakciji, a ovaj posao šalje
 * poruku dok prodavac ne odgovori 2xx, sa rastućim razmakom između pokušaja.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookService {

    private static final int MAX_PARALLEL = 20;
    private static final int MAX_ATTEMPTS = 10;
    /** Dok se poruka šalje, red je „rezervisan”, pa ga druga instanca PSP-a ne uzima. */
    private static final Duration LEASE = Duration.ofMinutes(1);
    private static final List<Duration> BACKOFF = List.of(
            Duration.ofSeconds(10), Duration.ofSeconds(30), Duration.ofMinutes(2), Duration.ofMinutes(10), Duration.ofHours(1));

    private final PaymentTransactionRepository transactions;
    private final WebhookClient webhookClient;
    private final KeyService keys;
    private final TransactionTemplate tx;
    private final Map<UUID, WorkerSlots> slotsByMerchant = new ConcurrentHashMap<>();

    @Scheduled(fixedDelay = 1_000, initialDelay = 10_000)
    public void deliverDue() {
        transactions.findMerchantsWithDueWebhooks(Instant.now()).forEach(this::deliverDue);
    }

    private void deliverDue(UUID merchantId) {
        WorkerSlots slots = slotsByMerchant.computeIfAbsent(merchantId, id -> new WorkerSlots(MAX_PARALLEL));
        int free = slots.free();
        if (free == 0) {
            return;
        }
        List<UUID> due = tx.execute(s -> {
            Instant now = Instant.now();
            List<PaymentTransaction> locked = transactions.lockDueWebhooks(merchantId, now, free);
            locked.forEach(t -> t.setWebhookNextAttemptAt(now.plus(LEASE)));
            return locked.stream().map(PaymentTransaction::getId).toList();
        });
        due.forEach(id -> slots.run(() -> deliver(id)));
    }

    private void deliver(UUID id) {
        PaymentTransaction t = transactions.findById(id).orElse(null);
        if (t == null) {
            return;
        }
        Merchant merchant = t.getMerchant();
        String error = null;
        try {
            webhookClient.send(merchant.getWebhookUrl(), merchant.getMerchantCode(), keys.merchantKey(merchant),
                    PaymentStatusMessage.from(t));
        } catch (RuntimeException e) {
            error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
        record(id, error);
    }

    private void record(UUID id, String error) {
        try {
            tx.executeWithoutResult(s -> {
                PaymentTransaction t = transactions.findById(id).orElseThrow();
                t.setWebhookAttempts(t.getWebhookAttempts() + 1);
                if (error == null) {
                    t.setWebhookStatus(WebhookStatus.DELIVERED);
                    t.setWebhookNextAttemptAt(null);
                    t.setWebhookLastError(null);
                    log.info("Webhook za transakciju {} isporučen ({})", id, t.getStatus());
                    return;
                }
                t.setWebhookLastError(error.length() > 200 ? error.substring(0, 200) : error);
                if (t.getWebhookAttempts() >= MAX_ATTEMPTS) {
                    t.setWebhookStatus(WebhookStatus.FAILED);
                    t.setWebhookNextAttemptAt(null);
                    log.warn("Webhook za transakciju {} nije isporučen posle {} pokušaja", id, MAX_ATTEMPTS);
                } else {
                    Duration delay = BACKOFF.get(Math.min(t.getWebhookAttempts(), BACKOFF.size()) - 1);
                    t.setWebhookNextAttemptAt(Instant.now().plus(delay));
                    log.warn("Webhook za transakciju {} nije isporučen ({}), novi pokušaj za {}", id, error, delay);
                }
            });
        } catch (OptimisticLockingFailureException e) {
            log.debug("Transakcija {} je u međuvremenu izmenjena; isporuka se beleži u sledećem krugu", id);
        }
    }
}
