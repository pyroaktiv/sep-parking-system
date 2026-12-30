package rs.ftn.sep.bank.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import rs.ftn.sep.bank.model.Merchant;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.model.PaymentRequestStatus;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, UUID> {

    Optional<PaymentRequest> findByMerchantAndStanAndPspTimestamp(Merchant merchant, String stan, Instant pspTimestamp);

    List<PaymentRequest> findByStatusAndExpiresAtBefore(PaymentRequestStatus status, Instant now);

    Optional<PaymentRequest> findByQrReference(String qrReference);

    @Modifying
    @Query("update PaymentRequest p set p.refundedAt = :now, p.version = p.version + 1 "
            + "where p.id = :id and p.refundedAt is null")
    int markRefunded(UUID id, Instant now);

    @Query("select p.refundedAt from PaymentRequest p where p.id = :id")
    Instant findRefundedAt(UUID id);
}
