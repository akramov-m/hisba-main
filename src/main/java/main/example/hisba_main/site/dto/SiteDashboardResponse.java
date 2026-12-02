package main.example.hisba_main.site.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record SiteDashboardResponse(
        UUID siteId,
        LocalDate from,
        LocalDate to,
        String zone,
        CountWithAdded products,
        CountWithShare onSale,
        AverageDiscount averageDiscount,
        PriceChanges priceChanges,
        CountWithShare outOfStock,
        CountWithAdded brands,
        List<PromotionDay> promotions
) {

    public record CountWithAdded(long total, long added) {
    }

    public record CountWithShare(long count, BigDecimal sharePercent) {
    }

    public record AverageDiscount(BigDecimal percent, BigDecimal changePp) {
    }

    public record PriceChanges(long total, long up, long down) {
    }

    public record PromotionDay(
            LocalDate date,
            long observedProducts,
            long onSaleProducts,
            BigDecimal averageDiscountPercent
    ) {
    }
}
