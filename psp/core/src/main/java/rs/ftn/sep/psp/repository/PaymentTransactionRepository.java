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

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

    Optional<PaymentTransaction> findByMerchantAndMerchantOrderId(Merchant merchant, String merchantOrderId);

    Optional<PaymentTransaction> findFirstByMerchantAndGlobalTransactionId(Merchant merchant, String globalTransactionId);

    Optional<PaymentTransaction> findByPaymentMethodCodeAndExternalId(String methodCode, String externalId);

    /** Povratna stranica banke zna samo PAYMENT_ID. */
    Optional<PaymentTransaction> findFirstByExternalId(String externalId);

    List<PaymentTransaction> findAllByOrderByCreatedAtDesc(Limit limit);

    List<PaymentTransaction> findByMerchantIdOrderByCreatedAtDesc(UUID merchantId, Limit limit);

    List<PaymentTransaction> findByMerchantClientIdOrderByCreatedAtDesc(UUID clientId, Limit limit);

    @Query(value = "select * from payment_transaction where (status = 'CREATED' "
            + "or (status = 'PENDING' and redirect_url is null)) and expires_at <= :now "
            + "order by expires_at limit :limit for update skip locked", nativeQuery = true)
    List<PaymentTransaction> lockExpiredWithoutAddress(Instant now, int limit);

    @Query(value = "select * from payment_transaction where status = 'PENDING' "
            + "and (next_check_at is null or next_check_at <= :now) and (redirect_url is not null or expires_at > :now) "
            + "order by next_check_at nulls first limit :limit for update skip locked", nativeQuery = true)
    List<PaymentTransaction> lockDueChecks(Instant now, int limit);

    @Query(value = "select * from payment_transaction where refund_status = 'REQUESTED' "
            + "and refund_next_attempt_at <= :now order by refund_next_attempt_at limit :limit "
            + "for update skip locked", nativeQuery = true)
    List<PaymentTransaction> lockDueRefunds(Instant now, int limit);

    @Query("select distinct t.merchant.id from PaymentTransaction t "
            + "where t.webhookStatus = rs.ftn.sep.psp.model.WebhookStatus.PENDING and t.webhookNextAttemptAt <= :now")
    List<UUID> findMerchantsWithDueWebhooks(Instant now);

    /**
     * Webhook-ovi kojima je došlo vreme slanja. SKIP LOCKED: više instanci PSP-a ne uzima isti red (5.2).
     */
    @Query(value = "select * from payment_transaction where webhook_status = 'PENDING' "
            + "and merchant_id = :merchantId and webhook_next_attempt_at <= :now "
            + "order by webhook_next_attempt_at limit :limit for update skip locked", nativeQuery = true)
    List<PaymentTransaction> lockDueWebhooks(UUID merchantId, Instant now, int limit);
}
