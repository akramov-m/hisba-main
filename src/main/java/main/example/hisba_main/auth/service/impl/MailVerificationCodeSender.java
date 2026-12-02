package main.example.hisba_main.auth.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.auth.config.AuthProperties;
import main.example.hisba_main.auth.service.VerificationCodeSender;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "hisba.auth.mail.enabled", havingValue = "true")
public class MailVerificationCodeSender implements VerificationCodeSender {

    static final String SUBJECT = "Hisba: tasdiqlash kodi";

    private final JavaMailSender mailSender;
    private final AuthProperties properties;

    @Override
    public void send(String email, String code, Duration validFor) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mail().from());
        message.setTo(email);
        message.setSubject(SUBJECT);
        message.setText(text(code, validFor));
        try {
            mailSender.send(message);
            log.info("Verification code sent: email={}", email);
        } catch (MailException e) {
            log.error("Failed to send verification code: email={}", email, e);
            throw e;
        }
    }

    static String text(String code, Duration validFor) {
        return "Assalomu alaykum!\n\n"
                + "Hisba'da ro'yxatdan o'tish uchun tasdiqlash kodingiz: " + code + "\n\n"
                + "Kod " + validFor.toMinutes() + " daqiqa amal qiladi. "
                + "Agar siz ro'yxatdan o'tmagan bo'lsangiz, bu xatga e'tibor bermang.";
    }
}
