package main.example.hisba_main.auth.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.common.util.Passwords;
import main.example.hisba_main.auth.config.AuthProperties;
import main.example.hisba_main.auth.dto.AuthTokenResponse;
import main.example.hisba_main.auth.dto.RegisterRequest;
import main.example.hisba_main.auth.dto.RegistrationResponse;
import main.example.hisba_main.auth.dto.ResendCodeRequest;
import main.example.hisba_main.auth.dto.VerifyRegistrationRequest;
import main.example.hisba_main.auth.entity.PendingRegistration;
import main.example.hisba_main.auth.mapper.PendingRegistrationMapper;
import main.example.hisba_main.auth.repository.PendingRegistrationRepository;
import main.example.hisba_main.auth.service.RegistrationService;
import main.example.hisba_main.auth.service.TokenService;
import main.example.hisba_main.auth.service.VerificationCodeSender;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.ConflictException;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.common.exception.TooManyRequestsException;
import main.example.hisba_main.common.util.Emails;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RegistrationServiceImpl implements RegistrationService {

    static final String INVALID_CODE = "Verification code is invalid";
    static final String EMAIL_TAKEN = "Email is already registered";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PendingRegistrationRepository pendingRegistrationRepository;
    private final PendingRegistrationMapper pendingRegistrationMapper;
    private final UserService userService;
    private final TokenService tokenService;
    private final VerificationCodeSender verificationCodeSender;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        String email = Emails.normalize(request.email());
        checkDomain(email);
        if (!Passwords.fitsBcrypt(request.password())) {
            throw new BadRequestException("password: must be at most " + Passwords.MAX_BYTES + " bytes");
        }
        if (userService.existsByEmail(email)) {
            throw new ConflictException(EMAIL_TAKEN);
        }
        Instant now = clock.instant();
        pendingRegistrationRepository.findByEmail(email).ifPresent(pending -> checkCooldown(pending, now));
        pendingRegistrationRepository.deleteByEmail(email);

        String code = newCode();
        PendingRegistration pending = pendingRegistrationMapper.toEntity(request,
                passwordEncoder.encode(request.password()), passwordEncoder.encode(code), now.plus(codeTtl()), now);

        PendingRegistration saved;
        try {
            saved = pendingRegistrationRepository.saveAndFlush(pending);
            log.info("Pending registration created: id={}, email={}, codeExpiresAt={}", saved.getId(), email,
                    saved.getCodeExpiresAt());
        } catch (RuntimeException e) {
            log.error("Failed to create pending registration: email={}", email, e);
            throw e;
        }

        verificationCodeSender.send(email, code, codeTtl());
        return pendingRegistrationMapper.toResponse(saved, resendCooldown());
    }

    @Override
    @Transactional
    public RegistrationResponse resend(ResendCodeRequest request) {
        String email = Emails.normalize(request.email());
        PendingRegistration pending = pendingRegistrationRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("No pending registration for " + email));
        Instant now = clock.instant();
        checkCooldown(pending, now);

        String code = newCode();
        pending.setCodeHash(passwordEncoder.encode(code));
        pending.setCodeExpiresAt(now.plus(codeTtl()));
        pending.setAttempts(0);
        pending.setLastSentAt(now);
        log.info("Verification code renewed: id={}, email={}, codeExpiresAt={}", pending.getId(), email,
                pending.getCodeExpiresAt());

        verificationCodeSender.send(email, code, codeTtl());
        return pendingRegistrationMapper.toResponse(pending, resendCooldown());
    }

    @Override
    @Transactional(noRollbackFor = BadRequestException.class)
    public AuthTokenResponse verify(VerifyRegistrationRequest request) {
        String email = Emails.normalize(request.email());
        PendingRegistration pending = pendingRegistrationRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException(INVALID_CODE));
        if (!pending.getCodeExpiresAt().isAfter(clock.instant())) {
            throw new BadRequestException("Verification code has expired, request a new one");
        }
        if (pending.getAttempts() >= properties.registration().maxAttempts()) {
            throw new BadRequestException("Too many wrong attempts, request a new code");
        }
        if (!passwordEncoder.matches(request.code(), pending.getCodeHash())) {
            pending.setAttempts(pending.getAttempts() + 1);
            log.warn("Wrong verification code: email={}, attempts={}", email, pending.getAttempts());
            throw new BadRequestException(INVALID_CODE);
        }
        if (userService.existsByEmail(email)) {
            throw new ConflictException(EMAIL_TAKEN);
        }

        UUID userId = userService.create(email, pending.getFullName(), pending.getPasswordHash(), Role.CITIZEN);
        pendingRegistrationRepository.delete(pending);
        log.info("Registration verified: userId={}, email={}", userId, email);
        return tokenService.issue(userService.getById(userId));
    }

    private void checkDomain(String email) {
        List<String> allowed = properties.registration().normalizedAllowedEmailDomains();
        if (!allowed.isEmpty() && !allowed.contains(Emails.domainOf(email))) {
            throw new BadRequestException("email: only " + String.join(", ", allowed) + " addresses can register");
        }
    }

    private void checkCooldown(PendingRegistration pending, Instant now) {
        Instant availableAt = pending.getLastSentAt().plus(resendCooldown());
        if (availableAt.isAfter(now)) {
            long seconds = Duration.between(now, availableAt).toSeconds() + 1;
            throw new TooManyRequestsException("Verification code was sent recently, try again in " + seconds + " s");
        }
    }

    private Duration codeTtl() {
        return properties.registration().codeTtl();
    }

    private Duration resendCooldown() {
        return properties.registration().resendCooldown();
    }

    static String newCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }
}
