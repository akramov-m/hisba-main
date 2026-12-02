package main.example.hisba_main.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

@ConfigurationProperties("hisba.auth")
public record AuthProperties(
        Jwt jwt,
        Registration registration,
        Mail mail
) {

    public record Jwt(
            String secret,
            String issuer,
            Duration accessTokenTtl,
            Duration refreshTokenTtl
    ) {
    }

    public record Registration(
            List<String> allowedEmailDomains,
            Duration codeTtl,
            Duration resendCooldown,
            int maxAttempts
    ) {

        public List<String> normalizedAllowedEmailDomains() {
            if (allowedEmailDomains == null) {
                return List.of();
            }
            return allowedEmailDomains.stream()
                    .filter(domain -> domain != null && !domain.isBlank())
                    .map(domain -> domain.trim().toLowerCase(Locale.ROOT))
                    .toList();
        }
    }

    public record Mail(
            boolean enabled,
            String from
    ) {
    }
}
