package main.example.hisba_main.user.service.impl;

import main.example.hisba_main.auth.service.TokenService;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.ConflictException;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.user.dto.EmployeeCreateRequest;
import main.example.hisba_main.user.dto.EmployeeUpdateRequest;
import main.example.hisba_main.user.dto.UserDetailsResponse;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmployeeServiceImplTest {

    private static final PasswordEncoder ENCODER = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private static final UUID ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

    private UserService userService;
    private TokenService tokenService;
    private EmployeeServiceImpl service;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        tokenService = mock(TokenService.class);
        service = new EmployeeServiceImpl(userService, tokenService, ENCODER);
    }

    @Test
    void create_hashesPasswordAndCreatesEmployeeRole() {
        when(userService.create(eq("xodim@raqobat.uz"), eq("Ali Valiyev"), anyString(), eq(Role.EMPLOYEE)))
                .thenReturn(ID);
        when(userService.findDetailsById(ID)).thenReturn(Optional.of(details(Role.EMPLOYEE, true)));

        UserDetailsResponse created = service.create(
                new EmployeeCreateRequest("xodim@raqobat.uz", "Secret123", "Ali Valiyev"));

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(userService).create(eq("xodim@raqobat.uz"), eq("Ali Valiyev"), hash.capture(), eq(Role.EMPLOYEE));
        assertThat(ENCODER.matches("Secret123", hash.getValue())).isTrue();
        assertThat(created.role()).isEqualTo(Role.EMPLOYEE);
    }

    @Test
    void create_takenEmailOrTooLongPassword_isRejected() {
        when(userService.existsByEmail("xodim@raqobat.uz")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new EmployeeCreateRequest("xodim@raqobat.uz", "Secret123", "Ali")))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.create(new EmployeeCreateRequest("new@raqobat.uz", "ё".repeat(40), "Ali")))
                .isInstanceOf(BadRequestException.class);
        verify(userService, never()).create(anyString(), anyString(), anyString(), any());
    }

    @Test
    void getById_citizenOrAdmin_isNotFound() {
        when(userService.findDetailsById(ID)).thenReturn(Optional.of(details(Role.ADMIN, true)));

        assertThatThrownBy(() -> service.getById(ID)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.deactivate(ID)).isInstanceOf(NotFoundException.class);
        verify(tokenService, never()).revokeAllForUser(any());
    }

    @Test
    void update_newPassword_changesHashAndEndsSessions() {
        when(userService.findDetailsById(ID)).thenReturn(Optional.of(details(Role.EMPLOYEE, true)));
        when(userService.update(ID, "xodim@raqobat.uz", "Ali", true)).thenReturn(details(Role.EMPLOYEE, true));

        service.update(ID, new EmployeeUpdateRequest("xodim@raqobat.uz", "Ali", true, "NewSecret123"));

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(userService).updatePasswordHash(eq(ID), hash.capture());
        assertThat(ENCODER.matches("NewSecret123", hash.getValue())).isTrue();
        verify(tokenService).revokeAllForUser(ID);
    }

    @Test
    void update_withoutPasswordWhileActive_keepsSessions() {
        when(userService.findDetailsById(ID)).thenReturn(Optional.of(details(Role.EMPLOYEE, true)));
        when(userService.update(ID, "xodim@raqobat.uz", "Ali", true)).thenReturn(details(Role.EMPLOYEE, true));

        service.update(ID, new EmployeeUpdateRequest("xodim@raqobat.uz", "Ali", true, null));

        verify(userService, never()).updatePasswordHash(any(), anyString());
        verify(tokenService, never()).revokeAllForUser(any());
    }

    @Test
    void deactivate_disablesAndEndsSessions() {
        when(userService.findDetailsById(ID)).thenReturn(Optional.of(details(Role.EMPLOYEE, true)));

        service.deactivate(ID);

        verify(userService).update(ID, "xodim@raqobat.uz", "Ali", false);
        verify(tokenService).revokeAllForUser(ID);
    }

    @Test
    void deactivate_alreadyDisabled_onlyEndsSessions() {
        when(userService.findDetailsById(ID)).thenReturn(Optional.of(details(Role.EMPLOYEE, false)));

        service.deactivate(ID);

        verify(userService, never()).update(any(), anyString(), anyString(), anyBoolean());
        verify(tokenService).revokeAllForUser(ID);
    }

    private static UserDetailsResponse details(Role role, boolean enabled) {
        return new UserDetailsResponse(ID, "xodim@raqobat.uz", "Ali", role, enabled, NOW, NOW);
    }
}
