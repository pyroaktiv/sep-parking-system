package rs.ftn.sep.psp.config;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.plugin.api.PluginDescriptor;
import rs.ftn.sep.psp.model.Client;
import rs.ftn.sep.psp.model.Merchant;
import rs.ftn.sep.psp.model.MerchantSubscription;
import rs.ftn.sep.psp.model.PaymentMethod;
import rs.ftn.sep.psp.model.PspUser;
import rs.ftn.sep.psp.model.Role;
import rs.ftn.sep.psp.repository.ClientRepository;
import rs.ftn.sep.psp.repository.MerchantRepository;
import rs.ftn.sep.psp.repository.MerchantSubscriptionRepository;
import rs.ftn.sep.psp.repository.PaymentMethodRepository;
import rs.ftn.sep.psp.repository.PspUserRepository;
import rs.ftn.sep.security.crypto.SecretCipher;

/**
 * Početni podaci pri prvom pokretanju. Tajne nisu u repozitorijumu (PCI DSS 8.6.2): ključevi se
 * preuzimaju iz fajlova tajni i čuvaju šifrovani, a početni administrator mora da promeni lozinku.
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    public static final String BANK_MERCHANT_SETTING = "bankMerchantId";

    private final PspProperties props;
    private final PspUserRepository users;
    private final ClientRepository clients;
    private final MerchantRepository merchants;
    private final PaymentMethodRepository methods;
    private final MerchantSubscriptionRepository subscriptions;
    private final SecretCipher cipher;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createAdmin();
        PspProperties.Seed seed = props.seed();
        PaymentMethod card = createBankMethod("CARD", "Platna kartica", "/card", seed.pluginCardKey());
        PaymentMethod qr = createBankMethod("QR", "IPS QR kod", "/qr", seed.pluginQrKey());
        createParkingMerchant(card, qr);
    }

    private void createAdmin() {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        PspUser admin = new PspUser();
        admin.setRole(Role.ADMIN);
        admin.setUsername("admin");
        admin.setFullName("Administrator PSP-a");
        admin.setPasswordHash(passwordEncoder.encode(props.adminInitialPassword().trim()));
        admin.setMustChangePassword(true);
        users.save(admin);
        log.info("Kreiran početni administrator 'admin' (lozinka iz tajne admin_initial_password)");
    }

    private PaymentMethod createBankMethod(String code, String name, String path, String key) {
        var existing = methods.findByCode(code);
        if (existing.isPresent() || isBlank(key)) {
            return existing.orElse(null);
        }
        String baseUrl = props.seed().bankPluginUrl() + path;
        PaymentMethod method = new PaymentMethod();
        method.setCode(code);
        method.setName(name);
        method.setBaseUrl(baseUrl);
        method.setLogoUrl(baseUrl + "/logo.svg");
        method.setSettingsSchema(List.of(new PluginDescriptor.Setting(BANK_MERCHANT_SETTING, "MERCHANT_ID kod banke", true)));
        method.setPluginSecretEnc(cipher.encrypt(SecretCipher.fromBase64(key)));
        log.info("Registrovan plug-in {} na {}", code, baseUrl);
        return methods.save(method);
    }

    private void createParkingMerchant(PaymentMethod card, PaymentMethod qr) {
        PspProperties.Seed seed = props.seed();
        if (isBlank(seed.parkingApiKey()) || merchants.existsByMerchantCode(seed.parkingMerchantCode())) {
            return;
        }
        Client client = new Client();
        client.setName("Parking servis Novi Sad");
        clients.save(client);

        Merchant merchant = new Merchant();
        merchant.setClient(client);
        merchant.setMerchantCode(seed.parkingMerchantCode());
        merchant.setName("Parking servis Novi Sad");
        merchant.setApiSecretEnc(cipher.encrypt(SecretCipher.fromBase64(seed.parkingApiKey())));
        merchant.setWebhookUrl(seed.parkingBackendUrl() + "/api/psp/webhook");
        merchant.setSuccessUrl(seed.parkingPublicUrl() + "/placanje/uspeh");
        merchant.setFailedUrl(seed.parkingPublicUrl() + "/placanje/neuspeh");
        merchant.setErrorUrl(seed.parkingPublicUrl() + "/placanje/greska");
        merchants.save(merchant);

        // QR se uključuje kroz portal klijenta kada plug-in bude spreman; uvek ostaje bar jedna aktivna metoda.
        subscribe(merchant, card, card != null);
        subscribe(merchant, qr, card == null);
        log.info("Kreiran prodavac {} (klijent '{}')", merchant.getMerchantCode(), client.getName());
    }

    private void subscribe(Merchant merchant, PaymentMethod method, boolean active) {
        if (method == null) {
            return;
        }
        MerchantSubscription subscription = new MerchantSubscription();
        subscription.setMerchant(merchant);
        subscription.setPaymentMethod(method);
        subscription.setSettings(Map.of(BANK_MERCHANT_SETTING, props.seed().bankMerchantId()));
        subscription.setActive(active);
        subscriptions.save(subscription);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
