package rs.ftn.sep.psp.service;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.plugin.api.PluginDescriptor;
import rs.ftn.sep.psp.dto.PortalDtos.ApiKeyResponse;
import rs.ftn.sep.psp.dto.PortalDtos.ClientResponse;
import rs.ftn.sep.psp.dto.PortalDtos.CreateClientRequest;
import rs.ftn.sep.psp.dto.PortalDtos.CreateUserRequest;
import rs.ftn.sep.psp.dto.PortalDtos.CreatedUserResponse;
import rs.ftn.sep.psp.dto.PortalDtos.MerchantRequest;
import rs.ftn.sep.psp.dto.PortalDtos.MerchantResponse;
import rs.ftn.sep.psp.dto.PortalDtos.MerchantUrlsRequest;
import rs.ftn.sep.psp.dto.PortalDtos.TransactionResponse;
import rs.ftn.sep.psp.dto.PortalDtos.UserSummary;
import rs.ftn.sep.psp.exception.ApiException;
import rs.ftn.sep.psp.model.Client;
import rs.ftn.sep.psp.model.Merchant;
import rs.ftn.sep.psp.model.MerchantSubscription;
import rs.ftn.sep.psp.model.PaymentMethod;
import rs.ftn.sep.psp.repository.ClientRepository;
import rs.ftn.sep.psp.repository.MerchantRepository;
import rs.ftn.sep.psp.repository.MerchantSubscriptionRepository;
import rs.ftn.sep.psp.repository.PaymentMethodRepository;
import rs.ftn.sep.psp.repository.PaymentTransactionRepository;
import rs.ftn.sep.psp.repository.PspUserRepository;
import rs.ftn.sep.security.crypto.SecretCipher;

/**
 * Klijenti, prodavci, pretplate i pregled transakcija. Metode koje prima {@code clientId} rade samo
 * nad prodavcima tog klijenta (provera vlasništva, PCI DSS 7.2.2); administrator ih poziva sa null.
 */
@Service
@RequiredArgsConstructor
public class PortalService {

    private static final Duration PREVIOUS_KEY_VALIDITY = Duration.ofHours(24);
    private static final Limit TRANSACTION_PAGE = Limit.of(200);

    private final ClientRepository clients;
    private final PspUserRepository users;
    private final MerchantRepository merchants;
    private final MerchantSubscriptionRepository subscriptions;
    private final PaymentMethodRepository methods;
    private final PaymentTransactionRepository transactions;
    private final AuthService authService;
    private final SecretCipher cipher;
    private final AuditService audit;

    // ------------------------------------------------------------------ klijenti (administrator)

    @Transactional(readOnly = true)
    public List<ClientResponse> clients() {
        return clients.findAllByOrderByName().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ClientResponse client(UUID clientId) {
        return toResponse(clients.findById(clientId).orElseThrow(() -> ApiException.notFound("Klijent")));
    }

    @Transactional
    public CreatedUserResponse createClient(CreateClientRequest request, String adminId) {
        Client client = new Client();
        client.setName(request.name().trim());
        clients.save(client);
        audit.log("USER", adminId, "CLIENT_CREATED", "CLIENT", client.getId().toString(), "SUCCESS",
                Map.of("name", client.getName()));
        String password = authService.createClientUser(client, request.userFullName(), request.username(), adminId);
        return new CreatedUserResponse(client.getId(), request.username().trim().toLowerCase(), password);
    }

    @Transactional
    public CreatedUserResponse addUser(UUID clientId, CreateUserRequest request, String adminId) {
        Client client = clients.findById(clientId).orElseThrow(() -> ApiException.notFound("Klijent"));
        String password = authService.createClientUser(client, request.fullName(), request.username(), adminId);
        return new CreatedUserResponse(client.getId(), request.username().trim().toLowerCase(), password);
    }

    // ------------------------------------------------------------------ prodavci

    @Transactional(readOnly = true)
    public List<MerchantResponse> merchants(UUID clientId) {
        return merchants.findByClientIdOrderByName(clientId).stream().map(this::toResponse).toList();
    }

    /** Novi prodavac dobija MERCHANT_ID i API_KEY (Tabela 1); ključ se prikazuje samo jednom. */
    @Transactional
    public ApiKeyResponse createMerchant(UUID clientId, MerchantRequest request, String adminId) {
        Client client = clients.findById(clientId).orElseThrow(() -> ApiException.notFound("Klijent"));
        if (merchants.existsByMerchantCode(request.merchantCode())) {
            throw ApiException.conflict("MERCHANT_CODE_TAKEN", "Prodavac sa ovim MERCHANT_ID već postoji.");
        }
        byte[] key = cipher.newKey();
        Merchant merchant = new Merchant();
        merchant.setClient(client);
        merchant.setMerchantCode(request.merchantCode());
        merchant.setName(request.name().trim());
        merchant.setApiSecretEnc(cipher.encrypt(key));
        merchant.setWebhookUrl(request.webhookUrl());
        merchant.setSuccessUrl(request.successUrl());
        merchant.setFailedUrl(request.failedUrl());
        merchant.setErrorUrl(request.errorUrl());
        merchants.save(merchant);
        audit.log("USER", adminId, "MERCHANT_CREATED", "MERCHANT", merchant.getId().toString(), "SUCCESS",
                Map.of("merchantCode", merchant.getMerchantCode(), "clientId", clientId.toString()));
        return new ApiKeyResponse(merchant.getMerchantCode(), SecretCipher.toBase64(key), null);
    }

    @Transactional
    public MerchantResponse updateUrls(UUID merchantId, UUID clientId, MerchantUrlsRequest request, String actorId) {
        Merchant merchant = merchant(merchantId, clientId);
        merchant.setWebhookUrl(request.webhookUrl());
        merchant.setSuccessUrl(request.successUrl());
        merchant.setFailedUrl(request.failedUrl());
        merchant.setErrorUrl(request.errorUrl());
        audit.log("USER", actorId, "MERCHANT_URLS_UPDATED", "MERCHANT", merchantId.toString(), "SUCCESS", null);
        return toResponse(merchant);
    }

    /** Rotacija API ključa: stari i novi važe istovremeno 24 sata, pa nema prekida (PCI DSS 8.6.3). */
    @Transactional
    public ApiKeyResponse rotateKey(UUID merchantId, UUID clientId, String actorId) {
        Merchant merchant = merchant(merchantId, clientId);
        byte[] key = cipher.newKey();
        Instant validUntil = Instant.now().plus(PREVIOUS_KEY_VALIDITY);
        merchant.setPreviousApiSecretEnc(merchant.getApiSecretEnc());
        merchant.setPreviousApiSecretValidUntil(validUntil);
        merchant.setApiSecretEnc(cipher.encrypt(key));
        audit.log("USER", actorId, "API_KEY_ROTATED", "MERCHANT", merchantId.toString(), "SUCCESS", null);
        return new ApiKeyResponse(merchant.getMerchantCode(), SecretCipher.toBase64(key), validUntil);
    }

    // ------------------------------------------------------------------ pretplate

    /**
     * Podešavanja pretplate (npr. MERCHANT_ID prodavca kod banke) unosi administrator PSP-a; klijent ih
     * vidi, ali ne menja (ugovor plug-ina, deskriptor). Nova pretplata je odmah aktivna.
     */
    @Transactional
    public MerchantResponse setSubscriptionSettings(UUID merchantId, String code, Map<String, String> input, String adminId) {
        Merchant merchant = merchant(merchantId, null);
        PaymentMethod method = methods.findByCode(code).orElseThrow(() -> ApiException.notFound("Način plaćanja"));
        Map<String, String> settings = validSettings(method, input);

        MerchantSubscription subscription = subscriptions.findByMerchantIdAndPaymentMethodCode(merchantId, code)
                .orElseGet(() -> {
                    MerchantSubscription created = new MerchantSubscription();
                    created.setMerchant(merchant);
                    created.setPaymentMethod(method);
                    return created;
                });
        subscription.setSettings(settings);
        subscriptions.save(subscription);
        audit.log("USER", adminId, "SUBSCRIPTION_UPDATED", "MERCHANT", merchantId.toString(), "SUCCESS",
                Map.of("method", code, "settings", settings));
        return toResponse(merchant);
    }

    /** Uključivanje i isključivanje metode, uz pravilo da prodavcu uvek ostaje bar jedna aktivna. */
    @Transactional
    public MerchantResponse setSubscriptionActive(UUID merchantId, UUID clientId, String code, boolean active, String actorId) {
        merchant(merchantId, clientId);
        Merchant merchant = merchants.lockById(merchantId).orElseThrow();
        MerchantSubscription subscription = subscriptions.findByMerchantIdAndPaymentMethodCode(merchantId, code)
                .orElseThrow(() -> ApiException.notFound("Pretplata"));
        if (subscription.isActive() == active) {
            return toResponse(merchant);
        }
        if (!active && subscriptions.countByMerchantIdAndActiveTrue(merchantId) <= 1) {
            throw ApiException.conflict("LAST_ACTIVE_METHOD", "Prodavcu mora ostati bar jedan aktivan način plaćanja.");
        }
        if (active) {
            validSettings(subscription.getPaymentMethod(), subscription.getSettings());
        }
        subscription.setActive(active);
        audit.log("USER", actorId, active ? "SUBSCRIPTION_ENABLED" : "SUBSCRIPTION_DISABLED", "MERCHANT",
                merchantId.toString(), "SUCCESS", Map.of("method", code));
        return toResponse(merchant);
    }

    // ------------------------------------------------------------------ transakcije

    @Transactional(readOnly = true)
    public List<TransactionResponse> transactions(UUID clientId, UUID merchantId) {
        var list = merchantId != null
                ? transactions.findByMerchantIdOrderByCreatedAtDesc(merchant(merchantId, clientId).getId(), TRANSACTION_PAGE)
                : clientId != null
                        ? transactions.findByMerchantClientIdOrderByCreatedAtDesc(clientId, TRANSACTION_PAGE)
                        : transactions.findAllByOrderByCreatedAtDesc(TRANSACTION_PAGE);
        return list.stream().map(TransactionResponse::from).toList();
    }

    // ------------------------------------------------------------------ pomoćno

    /** Prodavac drugog klijenta se ponaša kao da ne postoji. */
    private Merchant merchant(UUID merchantId, UUID clientId) {
        return merchants.findById(merchantId)
                .filter(m -> clientId == null || m.getClient().getId().equals(clientId))
                .orElseThrow(() -> ApiException.notFound("Prodavac"));
    }

    private static Map<String, String> validSettings(PaymentMethod method, Map<String, String> input) {
        Map<String, String> settings = new HashMap<>();
        List<PluginDescriptor.Setting> schema = method.getSettingsSchema() == null ? List.of() : method.getSettingsSchema();
        for (PluginDescriptor.Setting setting : schema) {
            String value = input == null ? null : input.get(setting.key());
            if (value != null && !value.isBlank()) {
                settings.put(setting.key(), value.trim());
            } else if (setting.required()) {
                throw ApiException.badRequest("MISSING_SETTING", "Podešavanje „" + setting.label() + "” je obavezno.");
            }
        }
        return settings;
    }

    private ClientResponse toResponse(Client client) {
        return new ClientResponse(client.getId(), client.getName(), client.isActive(),
                users.findByClientIdOrderByUsername(client.getId()).stream().map(UserSummary::from).toList(),
                merchants(client.getId()));
    }

    private MerchantResponse toResponse(Merchant merchant) {
        return MerchantResponse.from(merchant, subscriptions.findByMerchantIdOrderByPaymentMethodCode(merchant.getId()));
    }
}
