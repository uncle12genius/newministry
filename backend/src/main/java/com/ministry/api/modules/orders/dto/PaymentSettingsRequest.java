package com.ministry.api.modules.orders.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PaymentSettingsRequest(
        @NotEmpty @Size(max = 4) List<@Valid PaymentSettingsEntryRequest> methods
) {}
