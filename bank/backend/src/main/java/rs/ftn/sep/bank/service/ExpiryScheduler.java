package rs.ftn.sep.bank.service;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.model.PaymentRequestStatus;
import rs.ftn.sep.bank.repository.PaymentRequestRepository;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExpiryScheduler {

    private final PaymentRequestRepository paymentRequests;
    private final CardPaymentService cardPaymentService;

    @Scheduled(fixedDelay = 30_000)
    public void expireUnusedRequests() {
        for (PaymentRequest pr : paymentRequests.findByStatusAndExpiresAtBefore(PaymentRequestStatus.CREATED, Instant.now())) {
            try {
                cardPaymentService.expireIfDue(pr);
            } catch (OptimisticLockingFailureException e) {
                log.debug("Zahtev {} je u međuvremenu obrađen", pr.getId());
            }
        }
    }
}
