package rs.ftn.sep.psp.dto;

import jakarta.validation.constraints.NotBlank;

public record ChooseMethodRequest(@NotBlank String code) {
}
