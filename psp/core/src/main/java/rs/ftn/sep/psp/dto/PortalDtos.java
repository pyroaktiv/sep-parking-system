package rs.ftn.sep.psp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import rs.ftn.sep.plugin.api.PluginDescriptor;
import rs.ftn.sep.psp.model.Merchant;
import rs.ftn.sep.psp.model.MerchantSubscription;
import rs.ftn.sep.psp.model.PaymentMethod;
import rs.ftn.sep.psp.model.PaymentTransaction;
import rs.ftn.sep.psp.model.PspUser;

/** Poruke klijentskog i administratorskog portala. */
public final class PortalDtos {

    private static final String HTTPS = "https://\\S+";

    private PortalDtos() {
    }

    // ------------------------------------------------------------------ prijava

    /** Kod iz Authenticator aplikacije; prazan samo dok korisnik nije podesio MFA. */
    public record LoginRequest(@NotBlank String username, @NotBlank String password, String code) {
    }

    public record MfaSetupResponse(String secret, String otpAuthUri) {
    }

    public record MfaCodeRequest(@NotBlank String code) {
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 12, max = 72) String newPassword) {
    }

    public record UserResponse(UUID id, String username, String fullName, String role, UUID clientId, String clientName,
            boolean mustChangePassword, boolean mfaEnabled) {

        public static UserResponse from(PspUser u) {
            return new UserResponse(u.getId(), u.getUsername(), u.getFullName(), u.getRole().name(),
                    u.getClient() == null ? null : u.getClient().getId(),
                    u.getClient() == null ? null : u.getClient().getName(),
                    u.isMustChangePassword(), u.isMfaEnabled());
        }
    }

    // ------------------------------------------------------------------ klijenti i korisnici

    public record CreateClientRequest(@NotBlank @Size(max = 100) String name, @NotBlank @Size(max = 100) String userFullName,
            @NotBlank @Size(max = 254) String username) {
    }

    public record CreateUserRequest(@NotBlank @Size(max = 100) String fullName, @NotBlank @Size(max = 254) String username) {
    }

    /** Privremena lozinka se prikazuje samo jednom; korisnik je menja pri prvoj prijavi (PCI DSS 8.3.5). */
    public record CreatedUserResponse(UUID clientId, String username, String temporaryPassword) {
    }

    public record ClientResponse(UUID id, String name, boolean active, List<UserSummary> users, List<MerchantResponse> merchants) {
    }

    public record UserSummary(UUID id, String username, String fullName, boolean mustChangePassword, Instant lastLoginAt) {

        public static UserSummary from(PspUser u) {
            return new UserSummary(u.getId(), u.getUsername(), u.getFullName(), u.isMustChangePassword(), u.getLastLoginAt());
        }
    }

    /** Red u pregledu svih naloga (PCI DSS 7.2.4). */
    public record AccountResponse(UUID id, String username, String fullName, String role, String clientName, boolean active,
            boolean mfaEnabled, Instant lockedUntil, Instant lastLoginAt) {

        public static AccountResponse from(PspUser u) {
            return new AccountResponse(u.getId(), u.getUsername(), u.getFullName(), u.getRole().name(),
                    u.getClient() == null ? null : u.getClient().getName(), u.isActive(), u.isMfaEnabled(),
                    u.getLockedUntil(), u.getLastLoginAt());
        }
    }

    // ------------------------------------------------------------------ prodavci

    public record MerchantRequest(
            @NotBlank @Pattern(regexp = "[A-Z0-9][A-Z0-9-]{2,29}") String merchantCode,
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 500) @Pattern(regexp = HTTPS) String webhookUrl,
            @NotBlank @Size(max = 500) @Pattern(regexp = HTTPS) String successUrl,
            @NotBlank @Size(max = 500) @Pattern(regexp = HTTPS) String failedUrl,
            @NotBlank @Size(max = 500) @Pattern(regexp = HTTPS) String errorUrl) {
    }

    public record MerchantUrlsRequest(
            @NotBlank @Size(max = 500) @Pattern(regexp = HTTPS) String webhookUrl,
            @NotBlank @Size(max = 500) @Pattern(regexp = HTTPS) String successUrl,
            @NotBlank @Size(max = 500) @Pattern(regexp = HTTPS) String failedUrl,
            @NotBlank @Size(max = 500) @Pattern(regexp = HTTPS) String errorUrl) {
    }

    public record MerchantResponse(UUID id, UUID clientId, String clientName, String merchantCode, String name,
            String webhookUrl, String successUrl, String failedUrl, String errorUrl, boolean active,
            Instant previousKeyValidUntil, List<SubscriptionResponse> subscriptions) {

        public static MerchantResponse from(Merchant m, List<MerchantSubscription> subscriptions) {
            return new MerchantResponse(m.getId(), m.getClient().getId(), m.getClient().getName(), m.getMerchantCode(),
                    m.getName(), m.getWebhookUrl(), m.getSuccessUrl(), m.getFailedUrl(), m.getErrorUrl(), m.isActive(),
                    m.getPreviousApiSecretValidUntil(), subscriptions.stream().map(SubscriptionResponse::from).toList());
        }
    }

    /** API ključ (MERCHANT_PASSWORD / API_KEY) prikazuje se samo jednom, pri generisanju. */
    public record ApiKeyResponse(String merchantCode, String apiKey, Instant previousKeyValidUntil) {
    }

    public record SubscriptionResponse(String methodCode, String methodName, boolean active, boolean methodActive,
            Map<String, String> settings, List<PluginDescriptor.Setting> settingsSchema) {

        public static SubscriptionResponse from(MerchantSubscription s) {
            PaymentMethod m = s.getPaymentMethod();
            return new SubscriptionResponse(m.getCode(), m.getName(), s.isActive(), m.isActive(),
                    s.getSettings() == null ? Map.of() : s.getSettings(),
                    m.getSettingsSchema() == null ? List.of() : m.getSettingsSchema());
        }
    }

    public record SubscriptionSettingsRequest(@NotNull Map<String, String> settings) {
    }

    public record ActiveRequest(boolean active) {
    }

    // ------------------------------------------------------------------ registar plug-inova

    public record PaymentMethodRequest(
            @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,20}") String code,
            @NotBlank @Size(max = 500) @Pattern(regexp = HTTPS) String baseUrl,
            @NotBlank String pluginKey) {
    }

    public record PaymentMethodResponse(UUID id, String code, String name, String baseUrl, String logoUrl,
            List<PluginDescriptor.Setting> settingsSchema, boolean active) {

        public static PaymentMethodResponse from(PaymentMethod m) {
            return new PaymentMethodResponse(m.getId(), m.getCode(), m.getName(), m.getBaseUrl(), m.getLogoUrl(),
                    m.getSettingsSchema() == null ? List.of() : m.getSettingsSchema(), m.isActive());
        }
    }

    // ------------------------------------------------------------------ transakcije

    public record TransactionResponse(UUID id, String merchantCode, String merchantName, String merchantOrderId,
            long amount, String currency, String description, String status, String failureReason,
            String paymentMethod, String stan, String externalId, String globalTransactionId, Instant occurredAt,
            Instant createdAt, Instant expiresAt, String webhookStatus, int webhookAttempts, String webhookLastError,
            String refundStatus, String externalRefundId) {

        public static TransactionResponse from(PaymentTransaction t) {
            return new TransactionResponse(t.getId(), t.getMerchant().getMerchantCode(), t.getMerchant().getName(),
                    t.getMerchantOrderId(), t.getAmount(), t.getCurrency(), t.getDescription(), t.getStatus().name(),
                    t.getFailureReason(), t.getPaymentMethod() == null ? null : t.getPaymentMethod().getCode(),
                    t.getStan(), t.getExternalId(), t.getGlobalTransactionId(), t.getOccurredAt(), t.getCreatedAt(),
                    t.getExpiresAt(), t.getWebhookStatus() == null ? null : t.getWebhookStatus().name(),
                    t.getWebhookAttempts(), t.getWebhookLastError(),
                    t.getRefundStatus() == null ? null : t.getRefundStatus().name(), t.getExternalRefundId());
        }
    }
}
