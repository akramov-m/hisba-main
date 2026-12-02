package main.example.hisba_main.auth.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.auth.config.AuthProperties;
import main.example.hisba_main.auth.config.JwtConfig;
import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.auth.entity.RefreshToken;
import main.example.hisba_main.auth.mapper.RefreshTokenMapper;
import main.example.hisba_main.auth.repository.RefreshTokenRepository;
import main.example.hisba_main.auth.service.TokenService;
import main.example.hisba_main.common.exception.UnauthorizedException;
import main.example.hisba_main.user.dto.UserResponse;
import main.example.hisba_main.user.service.UserService;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TokenServiceImpl implements TokenService {

    static final String TOKEN_TYPE = "Bearer";
    static final String INVALID_REFRESH_TOKEN = "Refresh token is invalid or expired";
    private static final int REFRESH_TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtEncoder jwtEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenMapper refreshTokenMapper;
    private final UserService userService;
    private final AuthProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public AuthTokenResponse issue(UserResponse user) {
        Instant now = clock.instant();
        Instant accessTokenExpiresAt = now.plus(properties.jwt().accessTokenTtl());
        Instant refreshTokenExpiresAt = now.plus(properties.jwt().refreshTokenTtl());
        String accessToken = encodeAccessToken(user, now, accessTokenExpiresAt);
        String refreshToken = newRefreshToken();

        RefreshToken token = refreshTokenMapper.toEntity(userService.getReference(user.id()), hash(refreshToken),
                refreshTokenExpiresAt);

        try {
            RefreshToken saved = refreshTokenRepository.saveAndFlush(token);
            log.info("Refresh token created: id={}, userId={}, expiresAt={}", saved.getId(), user.id(),
                    refreshTokenExpiresAt);
        } catch (RuntimeException e) {
            log.error("Failed to create refresh token: userId={}", user.id(), e);
            throw e;
        }

        return new AuthTokenResponse(TOKEN_TYPE, accessToken, accessTokenExpiresAt, refreshToken,
                refreshTokenExpiresAt, user);
    }

    @Override
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthTokenResponse refresh(String refreshToken) {
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash(refreshToken))
                .orElseThrow(() -> new UnauthorizedException(INVALID_REFRESH_TOKEN));
        Instant now = clock.instant();
        UUID userId = token.getUser().getId();

        if (token.getRevokedAt() != null) {
            int revoked = refreshTokenRepository.revokeAllByUserId(userId, now);
            log.warn("Revoked refresh token reused, all sessions of the user revoked: userId={}, tokenId={}, revoked={}",
                    userId, token.getId(), revoked);
            throw new UnauthorizedException(INVALID_REFRESH_TOKEN);
        }
        if (!token.getExpiresAt().isAfter(now)) {
            throw new UnauthorizedException(INVALID_REFRESH_TOKEN);
        }
        UserResponse user = userService.findActiveById(userId)
                .orElseThrow(() -> new UnauthorizedException(INVALID_REFRESH_TOKEN));

        token.setRevokedAt(now);
        log.info("Refresh token rotated: tokenId={}, userId={}", token.getId(), userId);
        return issue(user);
    }

    @Override
    @Transactional
    public void revoke(String refreshToken) {
        refreshTokenRepository.findByTokenHash(hash(refreshToken))
                .filter(token -> token.getRevokedAt() == null)
                .ifPresent(token -> {
                    token.setRevokedAt(clock.instant());
                    log.info("Refresh token revoked (logout): tokenId={}", token.getId());
                });
    }

    @Override
    @Transactional
    public void revokeAllForUser(UUID userId) {
        try {
            int revoked = refreshTokenRepository.revokeAllByUserId(userId, clock.instant());
            log.info("All refresh tokens of the user revoked: userId={}, revoked={}", userId, revoked);
        } catch (RuntimeException e) {
            log.error("Failed to revoke refresh tokens: userId={}", userId, e);
            throw e;
        }
    }

    private String encodeAccessToken(UserResponse user, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.jwt().issuer())
                .subject(user.id().toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim(JwtConfig.EMAIL_CLAIM, user.email())
                .claim(JwtConfig.ROLE_CLAIM, user.role().name())
                .build();
        JwsHeader header = JwsHeader.with(JwtConfig.ALGORITHM).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    static String newRefreshToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String refreshToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(refreshToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
