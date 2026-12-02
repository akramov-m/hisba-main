package main.example.hisba_main.brand.repository;

import main.example.hisba_main.brand.entity.Brand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface BrandRepository extends JpaRepository<Brand, UUID> {

    @Query("select b.id from Brand b where b.normalizedName = :normalizedName")
    Optional<UUID> findIdByNormalizedName(@Param("normalizedName") String normalizedName);
}
