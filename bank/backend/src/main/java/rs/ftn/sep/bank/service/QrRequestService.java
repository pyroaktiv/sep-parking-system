package rs.ftn.sep.bank.service;

import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.bank.client.PublicApiClient;
import rs.ftn.sep.bank.config.QrProperties;
import rs.ftn.sep.bank.model.Merchant;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.repository.PaymentRequestRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class QrRequestService {

    public static final String MODEL = "97";

    private final ExchangeRateService exchangeRates;
    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;
    private final QrProperties props;
    private final PublicApiClient publicApi;
    private final PaymentRequestRepository paymentRequests;
    private final AuditService audit;

    public record QrRequestCreated(UUID paymentId) {
    }

    public void prepare(PaymentRequest pr) {
        ExchangeRateService.Conversion conversion =
                exchangeRates.convert(pr.getAmount(), pr.getCurrency(), ExchangeRateService.RSD);
        pr.setChargedAmount(conversion.amount());
        pr.setChargedCurrency(ExchangeRateService.RSD);
        pr.setExchangeRate(conversion.rate());
        pr.setQrReference(IpsQrCode.model97(nextReferenceNumber()));
        events.publishEvent(new QrRequestCreated(pr.getId()));
    }

    public String payload(PaymentRequest pr) {
        Merchant merchant = pr.getMerchant();
        return IpsQrCode.format(new IpsQrCode.Data(
                merchant.getAccount().getAccountNumber(),
                merchant.getName(),
                pr.getChargedAmount(),
                props.paymentCode(),
                "Plaćanje " + merchant.getName(),
                MODEL + pr.getQrReference()));
    }

    private String nextReferenceNumber() {
        Long value = jdbc.queryForObject("select nextval('qr_reference_seq')", Long.class);
        return String.format("%012d", value);
    }

    @Async
    @TransactionalEventListener
    public void checkOnNbs(QrRequestCreated event) {
        if (props.nbsValidatorUrl() == null || props.nbsValidatorUrl().isBlank()) {
            return;
        }
        PaymentRequest pr = paymentRequests.findById(event.paymentId()).orElse(null);
        if (pr == null) {
            return;
        }
        String payload = payload(pr);
        try {
            PublicApiClient.NbsResult result = publicApi.validateOnNbs(payload);
            boolean ok = result != null && result.s() != null && result.s().code() == 0;
            audit.log("SYSTEM", "nbs-validator", "QR_NBS_VALIDATED", "PAYMENT_REQUEST", pr.getId().toString(),
                    ok ? "SUCCESS" : "FAILURE",
                    result == null || result.s() == null ? null : Map.of("code", result.s().code(), "desc", String.valueOf(result.s().desc())));
            if (ok) {
                log.info("IPS QR kod za zahtev {} je ispravan po NBS validatoru", pr.getId());
            } else {
                log.warn("NBS validator je odbio IPS QR kod za zahtev {}: {}", pr.getId(), result == null ? null : result.e());
            }
        } catch (RestClientException e) {
            log.warn("NBS validator nije dostupan, kod za zahtev {} nije proveren: {}", pr.getId(), e.getMessage());
        }
    }
}
