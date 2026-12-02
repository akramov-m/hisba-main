package main.example.hisba_main.auth;

import main.example.hisba_main.auth.config.AuthProperties;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

public final class AuthTestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

    private AuthTestFixtures() {
    }

    public static AuthProperties properties() {
        return new AuthProperties(
                new AuthProperties.Jwt("test-secret-test-secret-test-secret-0123", "hisba-main",
                        Duration.ofMinutes(15), Duration.ofDays(30)),
                new AuthProperties.Registration(List.of("gmail.com"), Duration.ofMinutes(10),
                        Duration.ofSeconds(60), 5),
                new AuthProperties.Mail(false, ""));
    }
}
