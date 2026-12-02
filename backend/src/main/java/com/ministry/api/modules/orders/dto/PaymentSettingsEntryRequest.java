package com.ministry.api.modules.orders.dto;

import com.ministry.api.modules.orders.entity.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PaymentSettingsEntryRequest(
        @NotNull PaymentMethod method,
        @NotBlank @Size(max = 100) String displayName,
        @NotNull @Size(max = 2000) String publicInstructions,
        @Size(max = 150) String accountName,
        boolean enabled
) {}
