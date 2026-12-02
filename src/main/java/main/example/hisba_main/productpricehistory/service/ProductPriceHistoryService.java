package main.example.hisba_main.productpricehistory.service;

import main.example.hisba_main.productpricehistory.dto.DailyPromotionStats;
import main.example.hisba_main.productpricehistory.dto.PriceChangeStats;
import main.example.hisba_main.productpricehistory.dto.PriceSnapshotStats;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryCreateRequest;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryResponse;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

public interface ProductPriceHistoryService {

    boolean create(UUID productId, ProductPriceHistoryCreateRequest request, Instant scrapedAt);

    PriceSnapshotStats getPriceSnapshot(UUID siteId, Instant at);

    PriceChangeStats countPriceChanges(UUID siteId, Instant from, Instant to);

    List<DailyPromotionStats> getDailyPromotions(UUID siteId, Instant from, Instant to, ZoneId zone);

    ProductPriceHistoryResponse getHistory(UUID productId, Instant from, Instant to);
}
