package main.example.hisba_main.auth.service.impl;

import main.example.hisba_main.auth.config.AuthProperties;
import main.example.hisba_main.auth.config.JwtConfig;
import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.auth.entity.RefreshToken;
import main.example.hisba_main.auth.mapper.RefreshTokenMapper;
import main.example.hisba_main.auth.repository.RefreshTokenRepository;
import main.example.hisba_main.common.exception.UnauthorizedException;
import main.example.hisba_main.user.dto.UserResponse;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.entity.User;
import main.example.hisba_main.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static main.example.hisba_main.auth.AuthTestFixtures.NOW;
import static main.example.hisba_main.auth.AuthTestFixtures.properties;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TokenServiceImplTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UserResponse USER =
            new UserResponse(USER_ID, "ali.valiyev@gmail.com", "Ali Valiyev", Role.CITIZEN);

    private final AuthProperties properties = properties();
    private RefreshTokenRepository repository;
    private UserService userService;
    private TokenServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(RefreshTokenRepository.class);
        userService = mock(UserService.class);
        User user = mock(User.class);
        when(user.getId()).thenReturn(USER_ID);
        when(userService.getReference(USER_ID)).thenReturn(user);
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service = new TokenServiceImpl(new JwtConfig().jwtEncoder(properties), repository, new RefreshTokenMapper(),
                userService, properties, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void issue_signsAccessTokenAndStoresOnlyRefreshTokenHash() {
        AuthTokenResponse response = service.issue(USER);

        NimbusJwtDecoder decoder = (NimbusJwtDecoder) new JwtConfig().jwtDecoder(properties);
        JwtTimestampValidator timestamps = new JwtTimestampValidator();
        timestamps.setClock(Clock.fixed(NOW, ZoneOffset.UTC));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestamps, new JwtIssuerValidator("hisba-main")));
        Jwt jwt = decoder.decode(response.accessToken());
        assertThat(jwt.getSubject()).isEqualTo(USER_ID.toString());
        assertThat(jwt.getClaimAsString(JwtConfig.ROLE_CLAIM)).isEqualTo("CITIZEN");
        assertThat(jwt.getClaimAsString(JwtConfig.EMAIL_CLAIM)).isEqualTo("ali.valiyev@gmail.com");
        assertThat(response.accessTokenExpiresAt()).isEqualTo(NOW.plusSeconds(15 * 60));

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getTokenHash())
                .isEqualTo(TokenServiceImpl.hash(response.refreshToken()))
                .isNotEqualTo(response.refreshToken());
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plusSeconds(30L * 24 * 3600));
    }

    @Test
    void refresh_rotatesToken() {
        RefreshToken stored = storedToken(NOW.plusSeconds(3600), null);
        when(repository.findByTokenHash(TokenServiceImpl.hash("old"))).thenReturn(Optional.of(stored));
        when(userService.findActiveById(USER_ID)).thenReturn(Optional.of(USER));

        AuthTokenResponse response = service.refresh("old");

        assertThat(stored.getRevokedAt()).isEqualTo(NOW);
        assertThat(response.refreshToken()).isNotEqualTo("old");
        assertThat(response.user()).isEqualTo(USER);
    }

    @Test
    void refresh_withRevokedToken_revokesAllSessionsOfTheUser() {
        RefreshToken stored = storedToken(NOW.plusSeconds(3600), NOW.minusSeconds(10));
        when(repository.findByTokenHash(TokenServiceImpl.hash("stolen"))).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.refresh("stolen")).isInstanceOf(UnauthorizedException.class);
        verify(repository).revokeAllByUserId(USER_ID, NOW);
    }

    @Test
    void refresh_expiredOrUnknown_isUnauthorized() {
        RefreshToken expired = storedToken(NOW.minusSeconds(1), null);
        when(repository.findByTokenHash(TokenServiceImpl.hash("expired"))).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.refresh("expired")).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.refresh("unknown")).isInstanceOf(UnauthorizedException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void refresh_disabledUser_isUnauthorized() {
        RefreshToken stored = storedToken(NOW.plusSeconds(3600), null);
        when(repository.findByTokenHash(TokenServiceImpl.hash("old"))).thenReturn(Optional.of(stored));
        when(userService.findActiveById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refresh("old")).isInstanceOf(UnauthorizedException.class);
    }

    private RefreshToken storedToken(Instant expiresAt, Instant revokedAt) {
        RefreshToken token = new RefreshTokenMapper().toEntity(userService.getReference(USER_ID), "hash", expiresAt);
        token.setRevokedAt(revokedAt);
        return token;
    }
}
