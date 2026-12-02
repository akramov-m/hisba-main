package main.example.hisba_main.auth.dto;

import java.time.Instant;

public record RegistrationResponse(
        String email,
        Instant codeExpiresAt,
        Instant resendAvailableAt
) {
}
