package rs.ftn.sep.bank.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import rs.ftn.sep.bank.client.CallbackClient;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.repository.PaymentRequestRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class CallbackService {

    private static final long[] RETRY_DELAYS_MS = {0, 1_000, 3_000};

    private final PaymentRequestRepository paymentRequests;
    private final CallbackClient callbackClient;

    @Async
    @TransactionalEventListener
    public void onPaymentFinished(PaymentFinishedEvent event) {
        PaymentRequest pr = paymentRequests.findById(event.paymentId()).orElse(null);
        if (pr == null) {
            return;
        }
        for (long delay : RETRY_DELAYS_MS) {
            try {
                Thread.sleep(delay);
                callbackClient.send(pr.getMerchant().getPartner(), PaymentRequestService.toStatus(pr));
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException e) {
                log.warn("Callback za zahtev {} nije uspeo: {}", pr.getId(), e.getMessage());
            }
        }
        log.warn("Callback za zahtev {} nije isporučen; stanje pronalazi rekoncilijacija PSP-a", pr.getId());
    }
}
