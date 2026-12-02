package main.example.hisba_main.site.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.site.dto.SiteCreateRequest;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.entity.Site;
import main.example.hisba_main.site.mapper.SiteMapper;
import main.example.hisba_main.site.repository.SiteRepository;
import main.example.hisba_main.site.service.SiteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SiteServiceImpl implements SiteService {

    private final SiteRepository siteRepository;
    private final SiteMapper siteMapper;

    @Override
    public Optional<UUID> findIdByCode(String code) {
        return siteRepository.findIdByCode(code.trim());
    }

    @Override
    @Transactional
    public UUID create(SiteCreateRequest request) {
        Objects.requireNonNull(request.getCode(), "code");

        Site site = siteMapper.toEntity(request);

        try {
            Site saved = siteRepository.saveAndFlush(site);
            log.info("Site created: id={}, code={}, name={}, logoUrl={}", saved.getId(), saved.getCode(), saved.getName(),
                    saved.getLogoUrl());
            return saved.getId();
        } catch (RuntimeException e) {
            log.error("Failed to create site: code={}, name={}", site.getCode(), site.getName(), e);
            throw e;
        }
    }

    @Override
    public Site getReference(UUID siteId) {
        return siteRepository.getReferenceById(siteId);
    }

    @Override
    public List<SiteResponse> findAll() {
        return siteRepository.findAllResponses();
    }

    @Override
    public boolean existsById(UUID siteId) {
        return siteRepository.existsById(siteId);
    }

    @Override
    public long countAll() {
        return siteRepository.count();
    }
}
