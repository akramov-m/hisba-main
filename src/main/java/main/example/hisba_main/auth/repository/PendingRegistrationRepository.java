package main.example.hisba_main.auth.repository;

import main.example.hisba_main.auth.entity.PendingRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PendingRegistrationRepository extends JpaRepository<PendingRegistration, UUID> {

    Optional<PendingRegistration> findByEmail(String email);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PendingRegistration p where p.email = :email")
    int deleteByEmail(@Param("email") String email);
}
