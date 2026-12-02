package main.example.hisba_main.auth.service;

import java.time.Duration;

public interface VerificationCodeSender {

    void send(String email, String code, Duration validFor);
}
