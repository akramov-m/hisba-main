package main.example.hisba_main.auth.service.impl;

import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.auth.dto.LoginRequest;
import main.example.hisba_main.auth.service.TokenService;
import main.example.hisba_main.common.exception.UnauthorizedException;
import main.example.hisba_main.user.dto.UserCredentials;
import main.example.hisba_main.user.dto.UserResponse;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static main.example.hisba_main.auth.AuthTestFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceImplTest {

    private static final PasswordEncoder ENCODER = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private static final String EMAIL = "xodim@raqobat.uz";
    private static final UserResponse EMPLOYEE = new UserResponse(UUID.randomUUID(), EMAIL, "Xodim", Role.EMPLOYEE);

    private UserService userService;
    private TokenService tokenService;
    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        tokenService = mock(TokenService.class);
        service = new AuthServiceImpl(userService, tokenService, ENCODER);
    }

    @Test
    void login_rightPassword_issuesTokens() {
        when(userService.findCredentialsByEmail(EMAIL))
                .thenReturn(Optional.of(new UserCredentials(EMPLOYEE, ENCODER.encode("Secret123"), true)));
        AuthTokenResponse tokens = new AuthTokenResponse("Bearer", "access", NOW, "refresh", NOW, EMPLOYEE);
        when(tokenService.issue(EMPLOYEE)).thenReturn(tokens);

        assertThat(service.login(new LoginRequest(EMAIL, "Secret123"))).isEqualTo(tokens);
    }

    @Test
    void login_wrongPassword_unknownEmailOrDisabled_areUnauthorized() {
        when(userService.findCredentialsByEmail(EMAIL))
                .thenReturn(Optional.of(new UserCredentials(EMPLOYEE, ENCODER.encode("Secret123"), true)));
        when(userService.findCredentialsByEmail("disabled@gmail.com"))
                .thenReturn(Optional.of(new UserCredentials(EMPLOYEE, ENCODER.encode("Secret123"), false)));

        assertThatThrownBy(() -> service.login(new LoginRequest(EMAIL, "Wrong123")))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@gmail.com", "Secret123")))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.login(new LoginRequest("disabled@gmail.com", "Secret123")))
                .isInstanceOf(UnauthorizedException.class);
        verify(tokenService, never()).issue(any());
    }
}
