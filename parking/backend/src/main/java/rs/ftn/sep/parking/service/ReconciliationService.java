package rs.ftn.sep.parking.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.parking.client.PspClient;
import rs.ftn.sep.parking.dto.PspPaymentStatus;
import rs.ftn.sep.parking.repository.ParkingOrderRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReconciliationService {

    private static final String ACTOR = "reconciliation";

    private final ParkingOrderRepository orders;
    private final PspClient pspClient;
    private final PaymentService payments;

    @Scheduled(fixedDelay = 60_000, initialDelay = 20_000)
    public void reconcile() {
        if (forEach(orders.findOverdueIds(Instant.now()), this::checkStatus)) {
            forEach(orders.findRefundRequestedIds(), this::requestRefund);
        }
    }

    private void checkStatus(UUID orderId) {
        PspPaymentStatus status;
        try {
            status = pspClient.paymentStatus(orderId);
        } catch (HttpClientErrorException.NotFound e) {
            payments.handleMissingTransaction(orderId, ACTOR);
            return;
        }
        payments.handlePaymentStatus(status, "SYSTEM", ACTOR);
    }

    private void requestRefund(UUID orderId) {
        pspClient.requestRefund(orderId);
        payments.refundAccepted(orderId, ACTOR);
    }

    private static boolean forEach(List<UUID> orderIds, Consumer<UUID> step) {
        for (UUID orderId : orderIds) {
            try {
                step.accept(orderId);
            } catch (ResourceAccessException | HttpClientErrorException.TooManyRequests e) {
                log.warn("PSP trenutno ne odgovara, provera se nastavlja u sledećem krugu: {}", e.getMessage());
                return false;
            } catch (RestClientException | OptimisticLockingFailureException e) {
                log.warn("Provera naloga {} nije uspela: {}", orderId, e.getMessage());
            }
        }
        return true;
    }
}
