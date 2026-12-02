package main.example.hisba_main.user.service;

import main.example.hisba_main.user.dto.UserCredentials;
import main.example.hisba_main.user.dto.UserDetailsResponse;
import main.example.hisba_main.user.dto.UserPageResponse;
import main.example.hisba_main.user.dto.UserResponse;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.entity.User;

import java.util.Optional;
import java.util.UUID;

public interface UserService {

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);

    Optional<UserCredentials> findCredentialsByEmail(String email);

    Optional<UserResponse> findActiveById(UUID userId);

    UserResponse getById(UUID userId);

    Optional<UserDetailsResponse> findDetailsById(UUID userId);

    UserPageResponse search(Role role, String query, Boolean enabled, int page, int size);

    UUID create(String email, String fullName, String passwordHash, Role role);

    UserDetailsResponse update(UUID userId, String email, String fullName, boolean enabled);

    void updatePasswordHash(UUID userId, String passwordHash);

    User getReference(UUID userId);
}
