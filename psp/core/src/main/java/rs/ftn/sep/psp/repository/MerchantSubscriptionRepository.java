package rs.ftn.sep.psp.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.ftn.sep.psp.model.MerchantSubscription;

public interface MerchantSubscriptionRepository extends JpaRepository<MerchantSubscription, UUID> {

    List<MerchantSubscription> findByMerchantIdOrderByPaymentMethodCode(UUID merchantId);

    Optional<MerchantSubscription> findByMerchantIdAndPaymentMethodCode(UUID merchantId, String code);

    /** Metode koje checkout nudi: pretplata i plug-in su aktivni. */
    List<MerchantSubscription> findByMerchantIdAndActiveTrueAndPaymentMethodActiveTrueOrderByPaymentMethodCode(UUID merchantId);

    long countByMerchantIdAndActiveTrue(UUID merchantId);
}
