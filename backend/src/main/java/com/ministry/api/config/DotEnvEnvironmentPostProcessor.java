package com.ministry.api.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class DotEnvEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String PROPERTY_SOURCE_NAME = "backendDotEnv";
    private static final String DEVELOPMENT_PROFILE = "dev";

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 9;
    }

    @Override
    public void postProcessEnvironment(
            ConfigurableEnvironment environment,
            SpringApplication application
    ) {
        if (!shouldLoadDotEnv(environment)) {
            return;
        }

        Path envFile = findEnvFile().orElse(null);
        if (envFile == null) {
            throw new IllegalStateException(
                    "Development profile requires backend/.env (or .env when started from backend/)."
            );
        }

        addDotEnvPropertySource(environment, envFile);
    }

    static boolean shouldLoadDotEnv(ConfigurableEnvironment environment) {
        String configuredProfiles = environment.getProperty("spring.profiles.active");
        if (configuredProfiles != null && !configuredProfiles.isBlank()) {
            return includesDevelopmentProfile(configuredProfiles);
        }

        String[] activeProfiles = environment.getActiveProfiles();
        if (activeProfiles.length > 0) {
            return includesDevelopmentProfile(String.join(",", activeProfiles));
        }

        return true;
    }

    static void addDotEnvPropertySource(
            ConfigurableEnvironment environment,
            Path envFile
    ) {
        Map<String, Object> values = parseDotEnv(envFile);
        if (values.isEmpty()) {
            return;
        }

        MutablePropertySources propertySources = environment.getPropertySources();
        if (propertySources.contains(PROPERTY_SOURCE_NAME)) {
            propertySources.remove(PROPERTY_SOURCE_NAME);
        }

        MapPropertySource source = new MapPropertySource(PROPERTY_SOURCE_NAME, values);
        if (propertySources.contains("systemEnvironment")) {
            propertySources.addBefore("systemEnvironment", source);
        } else {
            propertySources.addFirst(source);
        }
    }

    private static boolean includesDevelopmentProfile(String profiles) {
        boolean developmentProfileActive = false;
        for (String profile : profiles.split(",")) {
            String normalizedProfile = profile.trim();
            if ("prod".equalsIgnoreCase(normalizedProfile)
                    || "production".equalsIgnoreCase(normalizedProfile)) {
                return false;
            }
            if (DEVELOPMENT_PROFILE.equalsIgnoreCase(normalizedProfile)) {
                developmentProfileActive = true;
            }
        }
        return developmentProfileActive;
    }

    private static Optional<Path> findEnvFile() {
        Path workingDirectory = Paths.get("").toAbsolutePath().normalize();
        Path[] candidates = {
                workingDirectory.resolve("backend").resolve(".env"),
                workingDirectory.resolve(".env")
        };

        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private static Map<String, Object> parseDotEnv(Path envFile) {
        Map<String, Object> values = new LinkedHashMap<>();
        try {
            int lineNumber = 0;
            for (String line : Files.readAllLines(envFile, StandardCharsets.UTF_8)) {
                lineNumber++;
                String entry = line.trim();
                if (lineNumber == 1 && entry.startsWith("\uFEFF")) {
                    entry = entry.substring(1).trim();
                }
                if (entry.isEmpty() || entry.startsWith("#")) {
                    continue;
                }
                if (entry.startsWith("export ")) {
                    entry = entry.substring("export ".length()).trim();
                }

                int separator = entry.indexOf('=');
                if (separator <= 0) {
                    throw invalidEntry(envFile, lineNumber);
                }

                String key = entry.substring(0, separator).trim();
                if (!key.matches("[A-Za-z_][A-Za-z0-9_]*")) {
                    throw invalidEntry(envFile, lineNumber);
                }

                String value = entry.substring(separator + 1).trim();
                if (value.startsWith("\"") || value.startsWith("'")) {
                    char quote = value.charAt(0);
                    if (value.length() < 2 || value.charAt(value.length() - 1) != quote) {
                        throw invalidEntry(envFile, lineNumber);
                    }
                    value = value.substring(1, value.length() - 1);
                }
                values.put(key, value);
                if ("SPRING_PROFILES_ACTIVE".equals(key)) {
                    values.put("spring.profiles.active", value);
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read development environment file " + envFile, ex);
        }
        return values;
    }

    private static IllegalStateException invalidEntry(Path envFile, int lineNumber) {
        return new IllegalStateException(
                "Invalid environment entry at " + envFile + ":" + lineNumber
                        + "; expected KEY=VALUE."
        );
    }
}
