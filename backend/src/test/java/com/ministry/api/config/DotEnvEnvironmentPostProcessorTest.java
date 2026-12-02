package com.ministry.api.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DotEnvEnvironmentPostProcessorTest {

    @TempDir
    Path tempDirectory;

    @Test
    void dotenvValuesOverrideWindowsEnvironmentVariables() throws IOException {
        Path envFile = tempDirectory.resolve(".env");
        Files.writeString(envFile, """
                DB_PASSWORD=dotenv-secret
                JWT_SECRET=abc+/==
                SPRING_PROFILES_ACTIVE=dev
                BOOTSTRAP_SUPER_ADMIN_PASSWORD="quoted=value"
                """);

        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().replace(
                "systemEnvironment",
                new MapPropertySource(
                        "systemEnvironment",
                        Map.of(
                                "DB_PASSWORD", "windows-secret",
                                "JWT_SECRET", "windows-url-safe"
                        )
                )
        );

        DotEnvEnvironmentPostProcessor.addDotEnvPropertySource(environment, envFile);

        assertEquals("dotenv-secret", environment.getProperty("DB_PASSWORD"));
        assertEquals("abc+/==", environment.getProperty("JWT_SECRET"));
        assertEquals("dev", environment.getProperty("spring.profiles.active"));
        assertEquals("quoted=value", environment.getProperty("BOOTSTRAP_SUPER_ADMIN_PASSWORD"));
    }

    @Test
    void dotenvLoadsForDevelopmentProfileButNotProduction() {
        StandardEnvironment development = new StandardEnvironment();
        development.setActiveProfiles("dev");
        StandardEnvironment production = new StandardEnvironment();
        production.setActiveProfiles("prod");
        StandardEnvironment mixed = new StandardEnvironment();
        mixed.setActiveProfiles("dev", "prod");

        assertTrue(DotEnvEnvironmentPostProcessor.shouldLoadDotEnv(development));
        assertFalse(DotEnvEnvironmentPostProcessor.shouldLoadDotEnv(production));
        assertFalse(DotEnvEnvironmentPostProcessor.shouldLoadDotEnv(mixed));
    }
}
