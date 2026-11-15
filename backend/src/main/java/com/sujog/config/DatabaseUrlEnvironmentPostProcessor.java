package com.sujog.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication application) {
        String databaseUrl = env.getProperty("DATABASE_URL");
        if (databaseUrl == null || databaseUrl.isBlank() || env.containsProperty("DB_URL")) {
            return;
        }
        convert(databaseUrl).ifPresent(parsed -> {
            Map<String, Object> props = new HashMap<>();
            props.put("spring.datasource.url", parsed.jdbcUrl());
            if (!env.containsProperty("DB_USER") && parsed.user() != null) {
                props.put("spring.datasource.username", parsed.user());
            }
            if (!env.containsProperty("DB_PASSWORD") && parsed.password() != null) {
                props.put("spring.datasource.password", parsed.password());
            }
            env.getPropertySources().addFirst(new MapPropertySource("databaseUrl", props));
        });
    }

    public static Optional<Parsed> convert(String databaseUrl) {
        try {
            URI uri = URI.create(databaseUrl.trim());
            String scheme = uri.getScheme();
            if (!"postgres".equals(scheme) && !"postgresql".equals(scheme) || uri.getHost() == null) {
                return Optional.empty();
            }
            String port = uri.getPort() > 0 ? ":" + uri.getPort() : "";
            String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
            String jdbc = "jdbc:postgresql://" + uri.getHost() + port + uri.getRawPath() + query;
            String user = null;
            String password = null;
            if (uri.getUserInfo() != null) {
                String[] parts = uri.getUserInfo().split(":", 2);
                user = parts[0];
                password = parts.length > 1 ? parts[1] : null;
            }
            return Optional.of(new Parsed(jdbc, user, password));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    public record Parsed(String jdbcUrl, String user, String password) {
    }
}
