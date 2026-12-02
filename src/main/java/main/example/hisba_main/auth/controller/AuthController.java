package main.example.hisba_main.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.auth.dto.LoginRequest;
import main.example.hisba_main.auth.dto.RefreshTokenRequest;
import main.example.hisba_main.auth.dto.RegisterRequest;
import main.example.hisba_main.auth.dto.RegistrationResponse;
import main.example.hisba_main.auth.dto.ResendCodeRequest;
import main.example.hisba_main.auth.dto.VerifyRegistrationRequest;
import main.example.hisba_main.auth.service.AuthService;
import main.example.hisba_main.auth.service.RegistrationService;
import main.example.hisba_main.auth.service.TokenService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth", description = "Citizen registration by e-mail code, login and JWT tokens")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final RegistrationService registrationService;
    private final AuthService authService;
    private final TokenService tokenService;

    @Operation(summary = "Citizen registration, step 1: send a 6-digit code to the e-mail")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RegistrationResponse register(@Valid @RequestBody RegisterRequest request) {
        return registrationService.register(request);
    }

    @Operation(summary = "Citizen registration: send a new code to the same e-mail")
    @PostMapping("/register/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RegistrationResponse resend(@Valid @RequestBody ResendCodeRequest request) {
        return registrationService.resend(request);
    }

    @Operation(summary = "Citizen registration, step 2: confirm the code, create the account and log in")
    @PostMapping("/register/verify")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthTokenResponse verify(@Valid @RequestBody VerifyRegistrationRequest request) {
        return registrationService.verify(request);
    }

    @Operation(summary = "Log in (citizen or employee) with e-mail and password")
    @PostMapping("/login")
    public AuthTokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "Get a new access token; the refresh token is rotated (the old one stops working)")
    @PostMapping("/refresh")
    public AuthTokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return tokenService.refresh(request.refreshToken());
    }

    @Operation(summary = "Log out: revoke the refresh token")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        tokenService.revoke(request.refreshToken());
    }
}
