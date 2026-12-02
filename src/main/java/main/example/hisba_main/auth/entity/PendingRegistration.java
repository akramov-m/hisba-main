package main.example.hisba_main.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import main.example.hisba_main.common.entity.BaseEntity;

import java.time.Instant;

@Entity
@Table(name = "pending_registrations",
        uniqueConstraints = @UniqueConstraint(name = "uk_pending_registrations_email", columnNames = "email"))
@Getter
@Setter
@NoArgsConstructor
public class PendingRegistration extends BaseEntity {

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "code_hash", nullable = false)
    private String codeHash;

    @Column(name = "code_expires_at", nullable = false)
    private Instant codeExpiresAt;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_sent_at", nullable = false)
    private Instant lastSentAt;
}
