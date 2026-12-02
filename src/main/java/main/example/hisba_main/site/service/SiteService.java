package main.example.hisba_main.site.service;

import main.example.hisba_main.site.dto.SiteCreateRequest;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.entity.Site;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SiteService {

    Optional<UUID> findIdByCode(String code);

    UUID create(SiteCreateRequest request);

    Site getReference(UUID siteId);

    List<SiteResponse> findAll();

    boolean existsById(UUID siteId);

    long countAll();
}
