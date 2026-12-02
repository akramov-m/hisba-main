package main.example.hisba_main.product.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.brand.dto.BrandResponse;
import main.example.hisba_main.brand.service.BrandService;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.product.dto.BrandCountStats;
import main.example.hisba_main.product.dto.ProductCountStats;
import main.example.hisba_main.product.dto.ProductCreateRequest;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.entity.Product;
import main.example.hisba_main.product.mapper.ProductMapper;
import main.example.hisba_main.product.repository.CountStatsView;
import main.example.hisba_main.product.repository.ProductRepository;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.site.service.SiteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final SiteService siteService;
    private final BrandService brandService;

    @Override
    public Optional<UUID> findIdBySiteIdAndExternalId(UUID siteId, String externalId) {
        return productRepository.findIdBySiteIdAndExternalId(siteId, externalId.trim());
    }

    @Override
    @Transactional
    public UUID create(UUID siteId, UUID brandId, ProductCreateRequest request, Instant scrapedAt) {
        Objects.requireNonNull(siteId, "siteId");
        Objects.requireNonNull(request.getExternalId(), "externalId");
        Objects.requireNonNull(request.getName(), "name");

        Product product = productMapper.toEntity(request, siteService.getReference(siteId),
                brandId != null ? brandService.getReference(brandId) : null, scrapedAt);

        try {
            Product saved = productRepository.saveAndFlush(product);
            log.info("Product created: id={}, siteId={}, brandId={}, externalId={}, name={}",
                    saved.getId(), siteId, brandId, saved.getExternalId(), saved.getName());
            return saved.getId();
        } catch (RuntimeException e) {
            log.error("Failed to create product: siteId={}, externalId={}, name={}",
                    siteId, request.getExternalId(), request.getName(), e);
            throw e;
        }
    }

    @Override
    @Transactional
    public void update(UUID productId, UUID brandId, ProductCreateRequest request, Instant scrapedAt) {
        Objects.requireNonNull(productId, "productId");
        Objects.requireNonNull(scrapedAt, "scrapedAt");

        try {
            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
            if (product.getLastScrapedAt() != null && scrapedAt.isBefore(product.getLastScrapedAt())) {
                log.info("Product update skipped, message older than last scrape: id={}, scrapedAt={}, lastScrapedAt={}",
                        productId, scrapedAt, product.getLastScrapedAt());
                return;
            }
            boolean changed = productMapper.applyUpdate(product, request,
                    brandId != null ? brandService.getReference(brandId) : null, scrapedAt);
            if (changed) {
                productRepository.saveAndFlush(product);
                log.info("Product updated: id={}, externalId={}, lastScrapedAt={}",
                        productId, product.getExternalId(), product.getLastScrapedAt());
            }
        } catch (RuntimeException e) {
            log.error("Failed to update product: id={}, externalId={}", productId, request.getExternalId(), e);
            throw e;
        }
    }

    @Override
    public Product getReference(UUID productId) {
        return productRepository.getReferenceById(productId);
    }

    @Override
    public List<BrandResponse> findBrandsBySiteId(UUID siteId) {
        return productRepository.findBrandsBySiteId(siteId);
    }

    @Override
    public ProductCountStats countProducts(UUID siteId, Instant from, Instant to) {
        CountStatsView view = productRepository.countProducts(siteId, from, to);
        return new ProductCountStats(view.getTotal(), view.getAdded());
    }

    @Override
    public BrandCountStats countBrands(UUID siteId, Instant from, Instant to) {
        CountStatsView view = productRepository.countBrands(siteId, from, to);
        return new BrandCountStats(view.getTotal(), view.getAdded());
    }

    @Override
    public ProductResponse getById(UUID productId) {
        return productRepository.findResponseById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
    }

    @Override
    public ProductResponse lookup(String siteCode, String url, String externalId) {
        if (isBlank(siteCode)) {
            throw new BadRequestException("siteCode is required");
        }
        if (isBlank(url) && isBlank(externalId)) {
            throw new BadRequestException("url or externalId is required");
        }
        UUID siteId = siteService.findIdByCode(siteCode)
                .orElseThrow(() -> new NotFoundException("Site not found: " + siteCode));

        Optional<ProductResponse> product = isBlank(externalId)
                ? Optional.empty()
                : productRepository.findResponseBySiteIdAndExternalId(siteId, externalId.trim());
        if (product.isEmpty() && !isBlank(url)) {
            product = productRepository.findResponseBySiteIdAndNormalizedUrl(siteId, productMapper.normalizeUrl(url));
        }
        return product.orElseThrow(() -> new NotFoundException(
                "Product not found: siteCode=" + siteCode + ", url=" + url + ", externalId=" + externalId));
    }

    @Override
    public boolean existsById(UUID productId) {
        return productRepository.existsById(productId);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
