package main.example.hisba_main.user.dto;

import main.example.hisba_main.user.entity.Role;

import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String fullName,
        Role role
) {
}
