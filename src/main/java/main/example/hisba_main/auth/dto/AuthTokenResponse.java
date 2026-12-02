package main.example.hisba_main.auth.dto;

import main.example.hisba_main.user.dto.UserResponse;

import java.time.Instant;

public record AuthTokenResponse(
        String tokenType,
        String accessToken,
        Instant accessTokenExpiresAt,
        String refreshToken,
        Instant refreshTokenExpiresAt,
        UserResponse user
) {
}
