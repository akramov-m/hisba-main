package main.example.hisba_main.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("hisba.users.bootstrap-admin")
public record AdminBootstrapProperties(
        String email,
        String password,
        String fullName
) {
}
