package rs.ftn.sep.bank.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import rs.ftn.sep.bank.model.Account;
import rs.ftn.sep.bank.model.PaymentRequest;
import rs.ftn.sep.bank.model.PaymentRequestStatus;
import rs.ftn.sep.bank.repository.AccountRepository;

@Service
@RequiredArgsConstructor
public class PaymentExecutionService {

    private static final DateTimeFormatter GT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final AccountRepository accounts;
    private final ExchangeRateService exchangeRates;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    public String charge(PaymentRequest pr, Account account, String actorType, String actorId) {
        long chargedAmount;
        String chargedCurrency = account.getCurrency();
        BigDecimal exchangeRate;
        if (pr.getChargedAmount() != null) {
            if (!chargedCurrency.equals(pr.getChargedCurrency())) {
                return ExchangeRateService.UNSUPPORTED_CURRENCY;
            }
            chargedAmount = pr.getChargedAmount();
            exchangeRate = pr.getExchangeRate();
        } else {
            ExchangeRateService.Conversion conversion;
            try {
                conversion = exchangeRates.convert(pr.getAmount(), pr.getCurrency(), chargedCurrency);
            } catch (ResponseStatusException e) {
                if (ExchangeRateService.UNSUPPORTED_CURRENCY.equals(e.getReason())) {
                    return ExchangeRateService.UNSUPPORTED_CURRENCY;
                }
                throw e;
            }
            chargedAmount = conversion.amount();
            exchangeRate = conversion.rate();
        }

        if (accounts.reserve(account.getId(), chargedAmount) == 0) {
            return "INSUFFICIENT_FUNDS";
        }

        pr.setPayerAccount(account);
        pr.setChargedAmount(chargedAmount);
        pr.setChargedCurrency(chargedCurrency);
        pr.setExchangeRate(exchangeRate);
        pr.setGlobalTransactionId(newGlobalTransactionId());
        pr.setAcquirerTimestamp(Instant.now());
        finish(pr, PaymentRequestStatus.SUCCESS, null, actorType, actorId);
        return null;
    }

    public void finish(PaymentRequest pr, PaymentRequestStatus status, String reason, String actorType, String actorId) {
        String from = pr.getStatus().name();
        pr.setStatus(status);
        pr.setFailureReason(reason);
        audit.statusChanged(actorType, actorId, pr.getId().toString(), from, status.name(), reason);
        events.publishEvent(new PaymentFinishedEvent(pr.getId()));
    }

    private static String newGlobalTransactionId() {
        byte[] random = new byte[5];
        ThreadLocalRandom.current().nextBytes(random);
        return "GT-" + LocalDate.now(ZoneOffset.UTC).format(GT_DATE) + "-" + HexFormat.of().withUpperCase().formatHex(random);
    }
}
