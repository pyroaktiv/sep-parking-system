package rs.ftn.sep.bank.dto;

import java.util.List;
import java.util.UUID;
import rs.ftn.sep.bank.model.Account;
import rs.ftn.sep.bank.model.BankUser;

public record MobileUserResponse(UUID id, String username, String fullName, List<AccountView> accounts) {

    public record AccountView(UUID id, String accountNumber, String currency, long available) {

        public static AccountView from(Account a) {
            return new AccountView(a.getId(), a.getAccountNumber(), a.getCurrency(), a.getAvailable());
        }
    }

    public static MobileUserResponse from(BankUser user, List<Account> accounts) {
        return new MobileUserResponse(user.getId(), user.getUsername(), user.getFullName(),
                accounts.stream().map(AccountView::from).toList());
    }
}
