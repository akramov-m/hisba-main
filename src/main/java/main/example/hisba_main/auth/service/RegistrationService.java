package main.example.hisba_main.auth.service;

import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.auth.dto.RegisterRequest;
import main.example.hisba_main.auth.dto.RegistrationResponse;
import main.example.hisba_main.auth.dto.ResendCodeRequest;
import main.example.hisba_main.auth.dto.VerifyRegistrationRequest;

public interface RegistrationService {

    RegistrationResponse register(RegisterRequest request);

    RegistrationResponse resend(ResendCodeRequest request);

    AuthTokenResponse verify(VerifyRegistrationRequest request);
}
