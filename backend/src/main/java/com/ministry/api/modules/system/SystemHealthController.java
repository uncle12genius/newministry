package com.ministry.api.modules.system;

import com.ministry.api.common.dto.HealthStatusDto;
import com.ministry.api.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Arrays;

@RestController
@RequestMapping("${app.api.base-path}/system")
@Tag(name = "System", description = "Foundation service health and readiness endpoints")
public class SystemHealthController {

    private final Environment environment;
    private final String serviceName;

    public SystemHealthController(
            Environment environment,
            @Value("${spring.application.name}") String serviceName
    ) {
        this.environment = environment;
        this.serviceName = serviceName;
    }

    @GetMapping("/health")
    @Operation(summary = "Service health check", description = "Returns the operational status of the API foundation.")
    public ResponseEntity<ApiResponse<HealthStatusDto>> health() {
        String activeProfiles = environment.getActiveProfiles().length > 0
                ? String.join(",", Arrays.asList(environment.getActiveProfiles()))
                : "default";

        HealthStatusDto status = new HealthStatusDto("UP", serviceName, activeProfiles, Instant.now());
        return ResponseEntity.ok(ApiResponse.ok(status, "Service is operational"));
    }
}
