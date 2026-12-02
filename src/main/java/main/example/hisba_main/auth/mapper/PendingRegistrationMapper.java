package main.example.hisba_main.auth.mapper;

import main.example.hisba_main.auth.dto.RegisterRequest;
import main.example.hisba_main.auth.dto.RegistrationResponse;
import main.example.hisba_main.auth.entity.PendingRegistration;
import main.example.hisba_main.common.util.Emails;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class PendingRegistrationMapper {

    public PendingRegistration toEntity(RegisterRequest request, String passwordHash, String codeHash,
                                        Instant codeExpiresAt, Instant sentAt) {
        PendingRegistration pending = new PendingRegistration();
        pending.setEmail(Emails.normalize(request.email()));
        pending.setFullName(request.fullName().trim());
        pending.setPasswordHash(passwordHash);
        pending.setCodeHash(codeHash);
        pending.setCodeExpiresAt(codeExpiresAt);
        pending.setAttempts(0);
        pending.setLastSentAt(sentAt);
        return pending;
    }

    public RegistrationResponse toResponse(PendingRegistration pending, Duration resendCooldown) {
        return new RegistrationResponse(pending.getEmail(), pending.getCodeExpiresAt(),
                pending.getLastSentAt().plus(resendCooldown));
    }
}
