package main.example.hisba_main.brand.service;

import main.example.hisba_main.brand.entity.Brand;

import java.util.Optional;
import java.util.UUID;

public interface BrandService {

    Optional<UUID> findIdByName(String name);

    UUID create(String name, String imageUrl);

    Brand getReference(UUID brandId);

    long countAll();
}
