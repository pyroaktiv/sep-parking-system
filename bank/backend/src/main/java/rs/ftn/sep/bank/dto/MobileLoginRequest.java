package rs.ftn.sep.bank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MobileLoginRequest(@NotBlank @Size(max = 254) String username, @NotBlank @Size(max = 128) String password) {

    @Override
    public String toString() {
        return "MobileLoginRequest[username=" + username + "]";
    }
}
