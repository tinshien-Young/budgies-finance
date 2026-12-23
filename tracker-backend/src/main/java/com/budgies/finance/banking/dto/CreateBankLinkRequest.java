package com.budgies.finance.banking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CreateBankLinkRequest(
        @NotBlank(message = "Mobile number is required for bank verification.")
        @Pattern(
                regexp = "^\\+[1-9]\\d{7,14}$",
                message = "Mobile number must use E.164 international format."
        )
        String mobile
) {
}
