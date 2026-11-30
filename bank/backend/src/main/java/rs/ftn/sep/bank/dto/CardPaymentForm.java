package rs.ftn.sep.bank.dto;

public record CardPaymentForm(String pan, String cardholderName, String expiry, String cvv) {

    @Override
    public String toString() {
        return "CardPaymentForm[***]";
    }
}
