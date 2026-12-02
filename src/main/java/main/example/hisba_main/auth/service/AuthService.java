package main.example.hisba_main.auth.service;

import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.auth.dto.LoginRequest;

public interface AuthService {

    AuthTokenResponse login(LoginRequest request);
}
