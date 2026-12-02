package main.example.hisba_main.auth.service.impl;

import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.auth.dto.RegisterRequest;
import main.example.hisba_main.auth.dto.RegistrationResponse;
import main.example.hisba_main.auth.dto.VerifyRegistrationRequest;
import main.example.hisba_main.auth.entity.PendingRegistration;
import main.example.hisba_main.auth.mapper.PendingRegistrationMapper;
import main.example.hisba_main.auth.repository.PendingRegistrationRepository;
import main.example.hisba_main.auth.service.TokenService;
import main.example.hisba_main.auth.service.VerificationCodeSender;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.ConflictException;
import main.example.hisba_main.common.exception.TooManyRequestsException;
import main.example.hisba_main.user.dto.UserResponse;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static main.example.hisba_main.auth.AuthTestFixtures.NOW;
import static main.example.hisba_main.auth.AuthTestFixtures.properties;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RegistrationServiceImplTest {

    private static final String EMAIL = "ali.valiyev@gmail.com";
    private static final PasswordEncoder ENCODER = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    private PendingRegistrationRepository repository;
    private UserService userService;
    private TokenService tokenService;
    private VerificationCodeSender codeSender;
    private RegistrationServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(PendingRegistrationRepository.class);
        userService = mock(UserService.class);
        tokenService = mock(TokenService.class);
        codeSender = mock(VerificationCodeSender.class);
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service = new RegistrationServiceImpl(repository, new PendingRegistrationMapper(), userService, tokenService,
                codeSender, ENCODER, properties(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void register_savesHashedDataAndSendsCode() {
        RegistrationResponse response = service.register(
                new RegisterRequest(" Ali.Valiyev@Gmail.com ", "Secret123", " Ali Valiyev "));

        ArgumentCaptor<PendingRegistration> saved = ArgumentCaptor.forClass(PendingRegistration.class);
        verify(repository).saveAndFlush(saved.capture());
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(codeSender).send(eq(EMAIL), code.capture(), eq(Duration.ofMinutes(10)));

        PendingRegistration pending = saved.getValue();
        assertThat(pending.getEmail()).isEqualTo(EMAIL);
        assertThat(pending.getFullName()).isEqualTo("Ali Valiyev");
        assertThat(ENCODER.matches("Secret123", pending.getPasswordHash())).isTrue();
        assertThat(code.getValue()).matches("\\d{6}");
        assertThat(ENCODER.matches(code.getValue(), pending.getCodeHash())).isTrue();
        assertThat(response).isEqualTo(new RegistrationResponse(EMAIL, NOW.plusSeconds(600), NOW.plusSeconds(60)));
    }

    @Test
    void register_rejectsOtherDomains() {
        assertThatThrownBy(() -> service.register(new RegisterRequest("ali@mail.ru", "Secret123", "Ali")))
                .isInstanceOf(BadRequestException.class);
        verify(codeSender, never()).send(anyString(), anyString(), any());
    }

    @Test
    void register_rejectsRegisteredEmail() {
        when(userService.existsByEmail(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest(EMAIL, "Secret123", "Ali")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void register_rejectsPasswordLongerThan72Bytes() {
        String password = "ё".repeat(40);

        assertThatThrownBy(() -> service.register(new RegisterRequest(EMAIL, password, "Ali")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void register_againWithinCooldown_isRejected() {
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(pending("123456", NOW.minusSeconds(30))));

        assertThatThrownBy(() -> service.register(new RegisterRequest(EMAIL, "Secret123", "Ali")))
                .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void verify_wrongCode_countsAttempt() {
        PendingRegistration pending = pending("123456", NOW);
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.verify(new VerifyRegistrationRequest(EMAIL, "654321")))
                .isInstanceOf(BadRequestException.class);
        assertThat(pending.getAttempts()).isEqualTo(1);
        verify(userService, never()).create(anyString(), anyString(), anyString(), any());
    }

    @Test
    void verify_afterMaxAttempts_isRejectedEvenWithRightCode() {
        PendingRegistration pending = pending("123456", NOW);
        pending.setAttempts(5);
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.verify(new VerifyRegistrationRequest(EMAIL, "123456")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Too many");
    }

    @Test
    void verify_expiredCode_isRejected() {
        PendingRegistration pending = pending("123456", NOW.minusSeconds(700));
        pending.setCodeExpiresAt(NOW.minusSeconds(100));
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.verify(new VerifyRegistrationRequest(EMAIL, "123456")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void verify_rightCode_createsCitizenAndLogsIn() {
        PendingRegistration pending = pending("123456", NOW);
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(pending));
        UUID userId = UUID.randomUUID();
        UserResponse user = new UserResponse(userId, EMAIL, "Ali Valiyev", Role.CITIZEN);
        when(userService.create(EMAIL, "Ali Valiyev", pending.getPasswordHash(), Role.CITIZEN)).thenReturn(userId);
        when(userService.getById(userId)).thenReturn(user);
        AuthTokenResponse tokens = new AuthTokenResponse("Bearer", "access", NOW, "refresh", NOW, user);
        when(tokenService.issue(user)).thenReturn(tokens);

        assertThat(service.verify(new VerifyRegistrationRequest(EMAIL, "123456"))).isEqualTo(tokens);
        verify(repository).delete(pending);
    }

    private static PendingRegistration pending(String code, Instant sentAt) {
        PendingRegistration pending = new PendingRegistration();
        pending.setEmail(EMAIL);
        pending.setFullName("Ali Valiyev");
        pending.setPasswordHash(ENCODER.encode("Secret123"));
        pending.setCodeHash(ENCODER.encode(code));
        pending.setCodeExpiresAt(sentAt.plusSeconds(600));
        pending.setLastSentAt(sentAt);
        return pending;
    }
}
