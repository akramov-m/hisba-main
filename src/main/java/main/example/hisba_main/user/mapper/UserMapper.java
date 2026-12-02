package main.example.hisba_main.user.mapper;

import main.example.hisba_main.common.util.Emails;
import main.example.hisba_main.user.dto.UserCredentials;
import main.example.hisba_main.user.dto.UserDetailsResponse;
import main.example.hisba_main.user.dto.UserResponse;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public User toEntity(String email, String fullName, String passwordHash, Role role) {
        User user = new User();
        user.setEmail(Emails.normalize(email));
        user.setFullName(fullName.trim());
        user.setPasswordHash(passwordHash);
        user.setRole(role);
        user.setEnabled(true);
        return user;
    }

    public void applyUpdate(User user, String email, String fullName, boolean enabled) {
        user.setEmail(Emails.normalize(email));
        user.setFullName(fullName.trim());
        user.setEnabled(enabled);
    }

    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
    }

    public UserDetailsResponse toDetailsResponse(User user) {
        return new UserDetailsResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(), user.isEnabled(),
                user.getCreatedAt(), user.getUpdatedAt());
    }

    public UserCredentials toCredentials(User user) {
        return new UserCredentials(toResponse(user), user.getPasswordHash(), user.isEnabled());
    }
}
