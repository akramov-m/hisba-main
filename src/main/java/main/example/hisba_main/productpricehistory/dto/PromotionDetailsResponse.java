package main.example.hisba_main.productpricehistory.dto;

import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.site.dto.SiteResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PromotionDetailsResponse(
        UUID id,
        PromotionStatus status,
        ProductResponse product,
        SiteResponse site,
        Instant startedAt,
        Instant endedAt,
        PromotionPrice firstPrice,
        PromotionPrice lastPrice,
        DuringPromotion duringPromotion,
        ProductPriceHistoryItem lastPriceBeforePromotion,
        PriceWindow before30Days,
        PriceWindow before120Days,
        List<ProductPriceHistoryItem> history
) {

    public record DuringPromotion(
            int observations,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            BigDecimal minDiscountPercent,
            BigDecimal maxDiscountPercent
    ) {
    }

    public record PriceWindow(
            Instant from,
            Instant to,
            int observations,
            int inStockObservations,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            BigDecimal averageAmount
    ) {
    }
}
