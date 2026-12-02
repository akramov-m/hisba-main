package main.example.hisba_main.user.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.common.util.Passwords;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.service.UserService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(AdminBootstrapProperties.class)
public class AdminBootstrapRunner implements ApplicationRunner {

    static final String DEFAULT_FULL_NAME = "Super admin";
    static final int MIN_PASSWORD_LENGTH = 8;

    private final AdminBootstrapProperties properties;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        if (userService.existsByRole(Role.ADMIN)) {
            log.info("Super admin already exists; ADMIN_* settings are ignored");
            return;
        }
        if (isBlank(properties.email()) || isBlank(properties.password())) {
            log.warn("No super admin yet: set ADMIN_EMAIL and ADMIN_PASSWORD to create one");
            return;
        }
        if (properties.password().length() < MIN_PASSWORD_LENGTH || !Passwords.fitsBcrypt(properties.password())) {
            throw new IllegalStateException("ADMIN_PASSWORD must be at least " + MIN_PASSWORD_LENGTH
                    + " characters and at most " + Passwords.MAX_BYTES + " bytes");
        }
        if (userService.existsByEmail(properties.email())) {
            log.warn("Super admin not created: e-mail {} already belongs to another account", properties.email());
            return;
        }
        String fullName = isBlank(properties.fullName()) ? DEFAULT_FULL_NAME : properties.fullName();
        userService.create(properties.email(), fullName, passwordEncoder.encode(properties.password()), Role.ADMIN);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
