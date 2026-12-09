package com.payment.ledger_api.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAccountRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "[A-Za-z0-9_-]+") String accountReference,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency) {
}
