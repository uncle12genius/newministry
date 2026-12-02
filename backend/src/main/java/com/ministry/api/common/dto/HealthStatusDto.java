package com.ministry.api.common.dto;

import java.time.Instant;

public record HealthStatusDto(
        String status,
        String service,
        String profile,
        Instant timestamp
) {}
