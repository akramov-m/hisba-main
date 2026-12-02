package main.example.hisba_main.auth.service;

import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.user.dto.UserResponse;

import java.util.UUID;

public interface TokenService {

    AuthTokenResponse issue(UserResponse user);

    AuthTokenResponse refresh(String refreshToken);

    void revoke(String refreshToken);

    void revokeAllForUser(UUID userId);
}
