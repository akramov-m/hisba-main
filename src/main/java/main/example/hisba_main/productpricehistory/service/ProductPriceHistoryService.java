package main.example.hisba_main.productpricehistory.service;

import main.example.hisba_main.productpricehistory.dto.BrandPriceActivityStats;
import main.example.hisba_main.productpricehistory.dto.BrandPriceSnapshotStats;
import main.example.hisba_main.productpricehistory.dto.DailyPromotionStats;
import main.example.hisba_main.productpricehistory.dto.PriceObservation;
import main.example.hisba_main.productpricehistory.dto.ProductObservations;
import main.example.hisba_main.productpricehistory.dto.PriceChangeStats;
import main.example.hisba_main.productpricehistory.dto.PriceSnapshotStats;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryCreateRequest;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryResponse;
import main.example.hisba_main.productpricehistory.dto.SitePromotionStats;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public interface ProductPriceHistoryService {

    boolean create(UUID productId, ProductPriceHistoryCreateRequest request, Instant scrapedAt);

    PriceSnapshotStats getPriceSnapshot(UUID siteId, Instant at);

    PriceChangeStats countPriceChanges(UUID siteId, Instant from, Instant to);

    PriceChangeStats countAllPriceChanges(Instant from, Instant to);

    List<SitePromotionStats> getPromotionsBySite(Instant at);

    List<BrandPriceSnapshotStats> getBrandPriceSnapshot(UUID siteId, Instant at);

    List<BrandPriceActivityStats> getBrandPriceActivity(UUID siteId, Instant from, Instant to);

    List<DailyPromotionStats> getDailyPromotions(UUID siteId, Instant from, Instant to, ZoneId zone);

    ProductPriceHistoryResponse getHistory(UUID productId, Instant from, Instant to);

    List<PriceObservation> findObservations(UUID productId);

    void forEachProductObservations(Consumer<ProductObservations> consumer);

    ProductPriceHistory getReference(UUID priceHistoryId);

    Optional<Instant> findLastReceivedAt();
}
