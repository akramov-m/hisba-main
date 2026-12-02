package main.example.hisba_main.site.repository;

import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.entity.Site;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SiteRepository extends JpaRepository<Site, UUID> {

    @Query("select s.id from Site s where s.code = :code")
    Optional<UUID> findIdByCode(@Param("code") String code);

    @Query("select new main.example.hisba_main.site.dto.SiteResponse(s.id, s.name, s.logoUrl) from Site s order by lower(s.name)")
    List<SiteResponse> findAllResponses();
}
