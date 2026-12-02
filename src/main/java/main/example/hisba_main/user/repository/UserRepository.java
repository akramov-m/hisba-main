package main.example.hisba_main.user.repository;

import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, UUID id);

    boolean existsByRole(Role role);

    @Query("""
            select u from User u
            where u.role = :role
              and (:enabled is null or u.enabled = :enabled)
              and (:q = '' or locate(:q, lower(u.email)) > 0 or locate(:q, lower(u.fullName)) > 0)
            order by u.createdAt desc, u.id""")
    Page<User> search(@Param("role") Role role, @Param("q") String q, @Param("enabled") Boolean enabled,
                      Pageable pageable);
}
