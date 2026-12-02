package main.example.hisba_main.site.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SitesOverviewResponse(
        long products,
        long sites,
        long brands,
        PriceChanges priceChanges,
        List<PromotionRank> promotionRanking
) {

    public record PriceChanges(long total, long up, long down, Instant from, Instant to) {
    }

    public record PromotionRank(
            int rank,
            UUID siteId,
            String name,
            String logoUrl,
            long onSaleProducts,
            long pricedProducts,
            BigDecimal sharePercent,
            BigDecimal averageDiscountPercent
    ) {
    }
}
