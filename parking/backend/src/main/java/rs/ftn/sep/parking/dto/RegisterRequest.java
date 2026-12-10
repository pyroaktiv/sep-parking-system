package rs.ftn.sep.parking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Size(min = 12, max = 72) String password) {
}
