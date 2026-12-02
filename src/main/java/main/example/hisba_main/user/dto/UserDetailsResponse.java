package main.example.hisba_main.user.dto;

import main.example.hisba_main.user.entity.Role;

import java.time.Instant;
import java.util.UUID;

public record UserDetailsResponse(
        UUID id,
        String email,
        String fullName,
        Role role,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
}
