package main.example.hisba_main.user.dto;

public record UserCredentials(
        UserResponse user,
        String passwordHash,
        boolean enabled
) {
}
