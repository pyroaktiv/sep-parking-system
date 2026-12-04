package rs.ftn.sep.bank.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.bank.model.Merchant;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.model.PaymentRequestStatus;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, UUID> {

    Optional<PaymentRequest> findByMerchantAndStanAndPspTimestamp(Merchant merchant, String stan, Instant pspTimestamp);

    List<PaymentRequest> findByStatusAndExpiresAtBefore(PaymentRequestStatus status, Instant now);

    Optional<PaymentRequest> findByQrReference(String qrReference);
}
