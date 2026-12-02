package main.example.hisba_main.productpricehistory.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.productpricehistory.dto.BrandPriceActivityStats;
import main.example.hisba_main.productpricehistory.dto.BrandPriceSnapshotStats;
import main.example.hisba_main.productpricehistory.dto.DailyPromotionStats;
import main.example.hisba_main.productpricehistory.dto.PriceChangeStats;
import main.example.hisba_main.productpricehistory.dto.PriceObservation;
import main.example.hisba_main.productpricehistory.dto.ProductObservations;
import main.example.hisba_main.productpricehistory.dto.PriceSnapshotStats;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryCreateRequest;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryResponse;
import main.example.hisba_main.productpricehistory.dto.ProductPriceObservation;
import main.example.hisba_main.productpricehistory.dto.SitePromotionStats;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;
import main.example.hisba_main.productpricehistory.mapper.ProductPriceHistoryMapper;
import main.example.hisba_main.productpricehistory.repository.PriceChangeView;
import main.example.hisba_main.productpricehistory.repository.PriceSnapshotView;
import main.example.hisba_main.productpricehistory.repository.ProductPriceHistoryRepository;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductPriceHistoryServiceImpl implements ProductPriceHistoryService {

    private final ProductPriceHistoryRepository productPriceHistoryRepository;
    private final ProductPriceHistoryMapper productPriceHistoryMapper;
    private final ProductService productService;

    @Override
    @Transactional
    public boolean create(UUID productId, ProductPriceHistoryCreateRequest request, Instant scrapedAt) {
        Objects.requireNonNull(productId, "productId");
        Objects.requireNonNull(request.getAmount(), "amount");
        Objects.requireNonNull(request.getCurrency(), "currency");
        Objects.requireNonNull(scrapedAt, "scrapedAt");

        if (productPriceHistoryRepository.existsByProductIdAndScrapedAt(productId, scrapedAt)) {
            log.debug("Price history already exists: productId={}, scrapedAt={}", productId, scrapedAt);
            return false;
        }

        ProductPriceHistory history =
                productPriceHistoryMapper.toEntity(request, productService.getReference(productId), scrapedAt);

        try {
            ProductPriceHistory saved = productPriceHistoryRepository.saveAndFlush(history);
            log.info("Price history created: id={}, productId={}, amount={} {}, scrapedAt={}",
                    saved.getId(), productId, saved.getAmount(), saved.getCurrency(), scrapedAt);
            return true;
        } catch (RuntimeException e) {
            log.error("Failed to create price history: productId={}, amount={} {}, scrapedAt={}",
                    productId, request.getAmount(), request.getCurrency(), scrapedAt, e);
            throw e;
        }
    }

    @Override
    public PriceSnapshotStats getPriceSnapshot(UUID siteId, Instant at) {
        PriceSnapshotView view = productPriceHistoryRepository.findPriceSnapshot(siteId, at);
        return new PriceSnapshotStats(view.getPricedProducts(), view.getOnSaleProducts(),
                view.getAverageDiscountPercent(), view.getOutOfStockProducts());
    }

    @Override
    public PriceChangeStats countPriceChanges(UUID siteId, Instant from, Instant to) {
        PriceChangeView view = productPriceHistoryRepository.countPriceChanges(siteId, from, to);
        return new PriceChangeStats(view.getUp(), view.getDown());
    }

    @Override
    public PriceChangeStats countAllPriceChanges(Instant from, Instant to) {
        PriceChangeView view = productPriceHistoryRepository.countAllPriceChanges(from, to);
        return new PriceChangeStats(view.getUp(), view.getDown());
    }

    @Override
    public List<SitePromotionStats> getPromotionsBySite(Instant at) {
        return productPriceHistoryRepository.findPromotionsBySite(at).stream()
                .map(view -> new SitePromotionStats(view.getSiteId(), view.getPricedProducts(),
                        view.getOnSaleProducts(), view.getAverageDiscountPercent()))
                .toList();
    }

    @Override
    public List<BrandPriceSnapshotStats> getBrandPriceSnapshot(UUID siteId, Instant at) {
        return productPriceHistoryRepository.findBrandPriceSnapshot(siteId, at).stream()
                .map(view -> new BrandPriceSnapshotStats(view.getBrandId(), view.getPricedProducts(),
                        view.getOnSaleProducts(), view.getAverageDiscountPercent(), view.getOutOfStockProducts()))
                .toList();
    }

    @Override
    public List<BrandPriceActivityStats> getBrandPriceActivity(UUID siteId, Instant from, Instant to) {
        return productPriceHistoryRepository.findBrandPriceActivity(siteId, from, to).stream()
                .map(view -> new BrandPriceActivityStats(view.getBrandId(), view.getUp(), view.getDown(),
                        view.getPromotionsStarted()))
                .toList();
    }

    @Override
    public List<DailyPromotionStats> getDailyPromotions(UUID siteId, Instant from, Instant to, ZoneId zone) {
        return productPriceHistoryRepository.findDailyPromotions(siteId, from, to, zone.getId()).stream()
                .map(view -> new DailyPromotionStats(view.getDay(), view.getObservedProducts(),
                        view.getOnSaleProducts(), view.getAverageDiscountPercent()))
                .toList();
    }

    @Override
    public ProductPriceHistoryResponse getHistory(UUID productId, Instant from, Instant to) {
        if (from.isAfter(to)) {
            throw new BadRequestException("from must not be after to");
        }
        if (!productService.existsById(productId)) {
            throw new NotFoundException("Product not found: " + productId);
        }
        return new ProductPriceHistoryResponse(productId,
                productPriceHistoryRepository.findItems(productId, from, to));
    }

    @Override
    public List<PriceObservation> findObservations(UUID productId) {
        return productPriceHistoryRepository.findObservations(productId);
    }

    @Override
    public void forEachProductObservations(Consumer<ProductObservations> consumer) {
        try (Stream<ProductPriceObservation> rows = productPriceHistoryRepository.streamAllObservations()) {
            UUID productId = null;
            UUID siteId = null;
            List<PriceObservation> observations = new ArrayList<>();
            for (ProductPriceObservation row : (Iterable<ProductPriceObservation>) rows::iterator) {
                if (!row.productId().equals(productId)) {
                    if (productId != null) {
                        consumer.accept(new ProductObservations(productId, siteId, observations));
                    }
                    productId = row.productId();
                    siteId = row.siteId();
                    observations = new ArrayList<>();
                }
                observations.add(row.toObservation());
            }
            if (productId != null) {
                consumer.accept(new ProductObservations(productId, siteId, observations));
            }
        }
    }

    @Override
    public ProductPriceHistory getReference(UUID priceHistoryId) {
        return productPriceHistoryRepository.getReferenceById(priceHistoryId);
    }

    @Override
    public Optional<Instant> findLastReceivedAt() {
        return productPriceHistoryRepository.findLastCreatedAt();
    }
}
