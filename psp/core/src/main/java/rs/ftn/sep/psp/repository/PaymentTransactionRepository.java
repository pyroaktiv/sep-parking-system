package rs.ftn.sep.psp.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import rs.ftn.sep.psp.model.Merchant;
import rs.ftn.sep.psp.model.PaymentTransaction;
import rs.ftn.sep.psp.model.TransactionStatus;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

    Optional<PaymentTransaction> findByMerchantAndMerchantOrderId(Merchant merchant, String merchantOrderId);

    Optional<PaymentTransaction> findFirstByMerchantAndGlobalTransactionId(Merchant merchant, String globalTransactionId);

    Optional<PaymentTransaction> findByPaymentMethodCodeAndExternalId(String methodCode, String externalId);

    /** Povratna stranica banke zna samo PAYMENT_ID. */
    Optional<PaymentTransaction> findFirstByExternalId(String externalId);

    List<PaymentTransaction> findAllByOrderByCreatedAtDesc(Limit limit);

    List<PaymentTransaction> findByMerchantIdOrderByCreatedAtDesc(UUID merchantId, Limit limit);

    List<PaymentTransaction> findByMerchantClientIdOrderByCreatedAtDesc(UUID clientId, Limit limit);

    /** Rekoncilijacija: način plaćanja nije izabran, a rok je prošao. */
    List<PaymentTransaction> findByStatusAndExpiresAtBefore(TransactionStatus status, Instant now, Limit limit);

    /** Rekoncilijacija: plaćanje u toku kome je prošao rok ili predugo čeka na ishod. */
    @Query("select t from PaymentTransaction t where t.status = rs.ftn.sep.psp.model.TransactionStatus.PENDING "
            + "and (t.expiresAt < :now or t.updatedAt < :stale) order by t.updatedAt")
    List<PaymentTransaction> findPendingToCheck(Instant now, Instant stale, Limit limit);

    /**
     * Webhook-ovi kojima je došlo vreme slanja. SKIP LOCKED: više instanci PSP-a ne uzima isti red (5.2).
     */
    @Query(value = "select * from payment_transaction where webhook_status = 'PENDING' "
            + "and webhook_next_attempt_at <= :now order by webhook_next_attempt_at limit :limit "
            + "for update skip locked", nativeQuery = true)
    List<PaymentTransaction> lockDueWebhooks(Instant now, int limit);
}
