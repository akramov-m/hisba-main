package main.example.hisba_main.auth.service.impl;

import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.auth.service.VerificationCodeSender;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@ConditionalOnProperty(name = "hisba.auth.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingVerificationCodeSender implements VerificationCodeSender {

    @Override
    public void send(String email, String code, Duration validFor) {
        log.warn("MAIL_ENABLED=false, e-mail is not sent. Verification code for {}: {} (valid {} min)",
                email, code, validFor.toMinutes());
    }
}
