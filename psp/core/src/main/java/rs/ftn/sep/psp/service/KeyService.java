package rs.ftn.sep.psp.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import rs.ftn.sep.psp.model.Merchant;
import rs.ftn.sep.psp.model.PaymentMethod;
import rs.ftn.sep.psp.repository.MerchantRepository;
import rs.ftn.sep.psp.repository.PaymentMethodRepository;
import rs.ftn.sep.security.crypto.SecretCipher;

/** HMAC ključevi veza parking ↔ PSP i psp-core ↔ plug-in (5.3); u bazi su šifrovani. */
@Service
@RequiredArgsConstructor
public class KeyService {

    private final MerchantRepository merchants;
    private final PaymentMethodRepository methods;
    private final SecretCipher cipher;

    /** Ključevi kojima prodavac sme da potpiše zahtev: trenutni i, 24 sata posle rotacije, prethodni. */
    public List<byte[]> merchantKeys(String merchantCode) {
        return merchants.findByMerchantCode(merchantCode)
                .filter(m -> m.isActive() && m.getClient().isActive())
                .map(this::validKeys)
                .orElse(List.of());
    }

    public byte[] merchantKey(Merchant merchant) {
        return cipher.decrypt(merchant.getApiSecretEnc());
    }

    /** Neaktivan plug-in i dalje sme da prijavljuje rezultate, jer plaćanja u toku moraju da se završe. */
    public List<byte[]> pluginKeys(String code) {
        return methods.findByCode(code).map(m -> List.of(pluginKey(m))).orElse(List.of());
    }

    public byte[] pluginKey(PaymentMethod method) {
        return cipher.decrypt(method.getPluginSecretEnc());
    }

    private List<byte[]> validKeys(Merchant merchant) {
        List<byte[]> keys = new ArrayList<>();
        keys.add(merchantKey(merchant));
        if (merchant.getPreviousApiSecretEnc() != null && merchant.getPreviousApiSecretValidUntil() != null
                && merchant.getPreviousApiSecretValidUntil().isAfter(Instant.now())) {
            keys.add(cipher.decrypt(merchant.getPreviousApiSecretEnc()));
        }
        return keys;
    }
}
