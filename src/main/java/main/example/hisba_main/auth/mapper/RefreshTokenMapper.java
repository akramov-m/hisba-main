package main.example.hisba_main.auth.mapper;

import main.example.hisba_main.auth.entity.RefreshToken;
import main.example.hisba_main.user.entity.User;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class RefreshTokenMapper {

    public RefreshToken toEntity(User user, String tokenHash, Instant expiresAt) {
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(tokenHash);
        token.setExpiresAt(expiresAt);
        return token;
    }
}
