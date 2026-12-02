package com.ministry.api.modules.orders.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyPaymentRequest(
        @NotBlank @Size(max = 100) String verifiedTransactionReference,
        @Size(max = 500) String note
) {}
