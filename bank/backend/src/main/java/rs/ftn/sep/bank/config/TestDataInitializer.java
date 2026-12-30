package rs.ftn.sep.bank.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.bank.model.Account;
import rs.ftn.sep.bank.model.BankUser;
import rs.ftn.sep.bank.model.Card;
import rs.ftn.sep.bank.model.Merchant;
import rs.ftn.sep.bank.model.Partner;
import rs.ftn.sep.bank.model.Role;
import rs.ftn.sep.bank.repository.AccountRepository;
import rs.ftn.sep.bank.repository.BankUserRepository;
import rs.ftn.sep.bank.repository.CardRepository;
import rs.ftn.sep.bank.repository.MerchantRepository;
import rs.ftn.sep.bank.repository.PartnerRepository;
import rs.ftn.sep.bank.service.CardBrandResolver;
import rs.ftn.sep.bank.service.CvvService;
import rs.ftn.sep.bank.service.PanHasher;

@Slf4j
@Component
@Profile("!prod")
@RequiredArgsConstructor
public class TestDataInitializer implements ApplicationRunner {

    public static final String PARTNER_CODE = "PSP-01";
    public static final String MERCHANT_ID = "BANK-MERCH-0001";
    public static final Path TEST_CARDS_FILE = Path.of(System.getProperty("java.io.tmpdir"), "test-kartice.txt");

    private static final String EUR_TEST_PAN = "5105105105105100";
    private static final List<String> TEST_PANS =
            List.of("4111111111111111", "5555555555554444", "4012888888881881", EUR_TEST_PAN);

    private final PartnerRepository partners;
    private final MerchantRepository merchants;
    private final AccountRepository accounts;
    private final BankUserRepository users;
    private final CardRepository cards;
    private final PanHasher panHasher;
    private final CvvService cvvService;
    private final Environment environment;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (partners.findByCode(PARTNER_CODE).isEmpty()) {
            seed();
        }
        if (cards.findByPanHash(panHasher.hash(EUR_TEST_PAN)).isEmpty()) {
            card(EUR_TEST_PAN, "ANA ANIC", YearMonth.now().plusYears(3),
                    account("265000000000000589", user("ana", "Ana Anić"), 100_000, "EUR"));
        }
        if (environment.acceptsProfiles(Profiles.of("dev"))) {
            writeTestCardsFile();
        }
    }

    private void seed() {

        Partner partner = new Partner();
        partner.setCode(PARTNER_CODE);
        partner.setName("PSP");
        partner.setCallbackUrl("https://psp.local:8451/callback");
        partner.setReturnUrl("https://psp.local:5174/checkout/povratak");
        partners.save(partner);

        Account merchantAccount = account("265000000000000104", null, 0);
        Merchant merchant = new Merchant();
        merchant.setMerchantId(MERCHANT_ID);
        merchant.setName("Parking servis Novi Sad");
        merchant.setAccount(merchantAccount);
        merchant.setPartner(partner);
        merchants.save(merchant);

        YearMonth valid = YearMonth.now().plusYears(3);
        card("4111111111111111", "PETAR PETROVIC", valid,
                account("265000000000000298", user("petar", "Petar Petrović"), 10_000_000));
        card("5555555555554444", "JOVANA JOVANOVIC", valid,
                account("265000000000000395", user("jovana", "Jovana Jovanović"), 5_000));
        card("4012888888881881", "MARKO MARKOVIC", YearMonth.of(2024, 1),
                account("265000000000000492", user("marko", "Marko Marković"), 10_000_000));
    }

    private BankUser user(String username, String fullName) {
        BankUser user = new BankUser();
        user.setUsername(username);
        user.setFullName(fullName);
        user.setRole(Role.CUSTOMER);
        user.setPasswordHash(new BCryptPasswordEncoder(12).encode(username + "12345678"));
        return users.save(user);
    }

    private Account account(String number, BankUser customer, long available) {
        return account(number, customer, available, "RSD");
    }

    private Account account(String number, BankUser customer, long available, String currency) {
        Account account = new Account();
        account.setAccountNumber(number);
        account.setCustomer(customer);
        account.setCurrency(currency);
        account.setAvailable(available);
        return accounts.save(account);
    }

    private void card(String pan, String holder, YearMonth expiry, Account account) {
        Card card = new Card();
        card.setAccount(account);
        card.setPanHash(panHasher.hash(pan));
        card.setPanBin(pan.substring(0, 6));
        card.setPanLast4(pan.substring(pan.length() - 4));
        card.setBrand(CardBrandResolver.resolve(pan).orElseThrow());
        card.setExpiryMonth(expiry.getMonthValue());
        card.setExpiryYear(expiry.getYear());
        card.setCardholderName(holder);
        cards.save(card);
        log.info("Test kartica {} ({})", card.maskedPan(), holder);
    }

    private void writeTestCardsFile() {
        StringBuilder text = new StringBuilder();
        for (String pan : TEST_PANS) {
            cards.findByPanHash(panHasher.hash(pan)).ifPresent(card -> text.append(String.format("%s  %s  %02d/%02d  CVV %s%n",
                    card.getCardholderName(), pan, card.getExpiryMonth(), card.getExpiryYear() % 100,
                    cvvService.compute(pan, card.getExpiryMonth(), card.getExpiryYear()))));
        }
        try {
            Files.writeString(TEST_CARDS_FILE, text.toString());
            log.info("Podaci test kartica su u {} (samo razvojni profil)", TEST_CARDS_FILE);
        } catch (IOException e) {
            log.warn("Podaci test kartica nisu upisani u {}", TEST_CARDS_FILE);
        }
    }
}
