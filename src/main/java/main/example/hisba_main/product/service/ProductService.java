package main.example.hisba_main.product.service;

import main.example.hisba_main.brand.dto.BrandResponse;
import main.example.hisba_main.product.dto.BrandCountStats;
import main.example.hisba_main.product.dto.BrandProductCountStats;
import main.example.hisba_main.product.dto.ProductCountStats;
import main.example.hisba_main.product.dto.ProductCreateRequest;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.entity.Product;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductService {

    Optional<UUID> findIdBySiteIdAndExternalId(UUID siteId, String externalId);

    UUID create(UUID siteId, UUID brandId, ProductCreateRequest request, Instant scrapedAt);

    Product getReference(UUID productId);

    List<BrandResponse> findBrandsBySiteId(UUID siteId);

    ProductCountStats countProducts(UUID siteId, Instant from, Instant to);

    BrandCountStats countBrands(UUID siteId, Instant from, Instant to);

    List<BrandProductCountStats> countProductsByBrand(UUID siteId, Instant from, Instant to);

    ProductResponse getById(UUID productId);

    List<ProductResponse> findResponsesByIds(Collection<UUID> productIds);

    ProductResponse lookup(String siteCode, String url, String externalId);

    boolean existsById(UUID productId);

    long countAll();
}
