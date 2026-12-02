package main.example.hisba_main.auth.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.common.util.Passwords;
import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.auth.dto.LoginRequest;
import main.example.hisba_main.auth.service.AuthService;
import main.example.hisba_main.auth.service.TokenService;
import main.example.hisba_main.common.exception.UnauthorizedException;
import main.example.hisba_main.user.dto.UserCredentials;
import main.example.hisba_main.user.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    static final String INVALID_CREDENTIALS = "Invalid email or password";

    private final UserService userService;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public AuthTokenResponse login(LoginRequest request) {
        if (!Passwords.fitsBcrypt(request.password())) {
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }
        UserCredentials credentials = userService.findCredentialsByEmail(request.email())
                .filter(UserCredentials::enabled)
                .filter(found -> passwordEncoder.matches(request.password(), found.passwordHash()))
                .orElseThrow(() -> {
                    log.warn("Failed login: email={}", request.email());
                    return new UnauthorizedException(INVALID_CREDENTIALS);
                });
        log.info("User logged in: userId={}, role={}", credentials.user().id(), credentials.user().role());
        return tokenService.issue(credentials.user());
    }
}
