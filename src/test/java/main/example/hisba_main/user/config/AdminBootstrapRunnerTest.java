package main.example.hisba_main.user.config;

import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminBootstrapRunnerTest {

    private final UserService userService = mock(UserService.class);

    @Test
    void noAdminYet_createsOneWithDefaultName() {
        runner("admin@hisba.uz", "AdminSecret1", null).run(null);

        verify(userService).create(eq("admin@hisba.uz"), eq("Super admin"), anyString(), eq(Role.ADMIN));
    }

    @Test
    void adminAlreadyExists_createsNothing() {
        when(userService.existsByRole(Role.ADMIN)).thenReturn(true);

        runner("other@hisba.uz", "AdminSecret1", "Other").run(null);

        verify(userService, never()).create(anyString(), anyString(), anyString(), any());
    }

    @Test
    void notConfiguredOrEmailTaken_createsNothing() {
        runner("", "", null).run(null);
        when(userService.existsByEmail("taken@gmail.com")).thenReturn(true);
        runner("taken@gmail.com", "AdminSecret1", null).run(null);

        verify(userService, never()).create(anyString(), anyString(), anyString(), any());
    }

    @Test
    void shortPassword_failsStartup() {
        assertThatThrownBy(() -> runner("admin@hisba.uz", "short", null).run(null))
                .isInstanceOf(IllegalStateException.class);
    }

    private AdminBootstrapRunner runner(String email, String password, String fullName) {
        return new AdminBootstrapRunner(new AdminBootstrapProperties(email, password, fullName), userService,
                PasswordEncoderFactories.createDelegatingPasswordEncoder());
    }
}
