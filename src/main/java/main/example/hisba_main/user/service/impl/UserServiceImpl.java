package main.example.hisba_main.user.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.common.exception.ConflictException;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.common.util.Emails;
import main.example.hisba_main.user.dto.UserCredentials;
import main.example.hisba_main.user.dto.UserDetailsResponse;
import main.example.hisba_main.user.dto.UserPageResponse;
import main.example.hisba_main.user.dto.UserResponse;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.entity.User;
import main.example.hisba_main.user.mapper.UserMapper;
import main.example.hisba_main.user.repository.UserRepository;
import main.example.hisba_main.user.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(Emails.normalize(email));
    }

    @Override
    public Optional<UserCredentials> findCredentialsByEmail(String email) {
        return userRepository.findByEmail(Emails.normalize(email)).map(userMapper::toCredentials);
    }

    @Override
    public Optional<UserResponse> findActiveById(UUID userId) {
        return userRepository.findById(userId)
                .filter(User::isEnabled)
                .map(userMapper::toResponse);
    }

    @Override
    public UserResponse getById(UUID userId) {
        return userRepository.findById(userId)
                .map(userMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));
    }

    @Override
    @Transactional
    public UUID create(String email, String fullName, String passwordHash, Role role) {
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(passwordHash, "passwordHash");
        Objects.requireNonNull(role, "role");

        User user = userMapper.toEntity(email, fullName, passwordHash, role);

        try {
            User saved = userRepository.saveAndFlush(user);
            log.info("User created: id={}, email={}, role={}", saved.getId(), saved.getEmail(), saved.getRole());
            return saved.getId();
        } catch (RuntimeException e) {
            log.error("Failed to create user: email={}, role={}", user.getEmail(), role, e);
            throw e;
        }
    }

    @Override
    public boolean existsByRole(Role role) {
        return userRepository.existsByRole(role);
    }

    @Override
    public Optional<UserDetailsResponse> findDetailsById(UUID userId) {
        return userRepository.findById(userId).map(userMapper::toDetailsResponse);
    }

    @Override
    public UserPageResponse search(Role role, String query, Boolean enabled, int page, int size) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Page<User> users = userRepository.search(role, q, enabled, PageRequest.of(page, size));
        return new UserPageResponse(users.map(userMapper::toDetailsResponse).getContent(), page, size,
                users.getTotalElements(), users.getTotalPages());
    }

    @Override
    @Transactional
    public UserDetailsResponse update(UUID userId, String email, String fullName, boolean enabled) {
        User user = find(userId);
        String normalizedEmail = Emails.normalize(email);
        if (userRepository.existsByEmailAndIdNot(normalizedEmail, userId)) {
            throw new ConflictException("Email is already registered: " + normalizedEmail);
        }
        userMapper.applyUpdate(user, email, fullName, enabled);

        try {
            User saved = userRepository.saveAndFlush(user);
            log.info("User updated: id={}, email={}, role={}, enabled={}", saved.getId(), saved.getEmail(),
                    saved.getRole(), saved.isEnabled());
            return userMapper.toDetailsResponse(saved);
        } catch (RuntimeException e) {
            log.error("Failed to update user: id={}, email={}", userId, normalizedEmail, e);
            throw e;
        }
    }

    @Override
    @Transactional
    public void updatePasswordHash(UUID userId, String passwordHash) {
        Objects.requireNonNull(passwordHash, "passwordHash");
        User user = find(userId);
        user.setPasswordHash(passwordHash);

        try {
            userRepository.saveAndFlush(user);
            log.info("User password changed: id={}", userId);
        } catch (RuntimeException e) {
            log.error("Failed to change user password: id={}", userId, e);
            throw e;
        }
    }

    @Override
    public User getReference(UUID userId) {
        return userRepository.getReferenceById(userId);
    }

    private User find(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));
    }
}
