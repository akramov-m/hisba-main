package main.example.hisba_main.brand.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.brand.entity.Brand;
import main.example.hisba_main.brand.mapper.BrandMapper;
import main.example.hisba_main.brand.repository.BrandRepository;
import main.example.hisba_main.brand.service.BrandService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BrandServiceImpl implements BrandService {

    private final BrandRepository brandRepository;
    private final BrandMapper brandMapper;

    @Override
    public Optional<UUID> findIdByName(String name) {
        return brandRepository.findIdByNormalizedName(brandMapper.normalize(name));
    }

    @Override
    @Transactional
    public UUID create(String name, String imageUrl) {
        Objects.requireNonNull(name, "name");

        Brand brand = brandMapper.toEntity(name, imageUrl);

        try {
            Brand saved = brandRepository.saveAndFlush(brand);
            log.info("Brand created: id={}, name={}, normalizedName={}, imageUrl={}",
                    saved.getId(), saved.getName(), saved.getNormalizedName(), saved.getImageUrl());
            return saved.getId();
        } catch (RuntimeException e) {
            log.error("Failed to create brand: name={}", name, e);
            throw e;
        }
    }

    @Override
    public Brand getReference(UUID brandId) {
        return brandRepository.getReferenceById(brandId);
    }

    @Override
    public long countAll() {
        return brandRepository.count();
    }
}
