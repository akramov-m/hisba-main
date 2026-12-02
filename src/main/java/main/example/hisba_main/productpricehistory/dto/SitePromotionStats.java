package main.example.hisba_main.productpricehistory.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record SitePromotionStats(
        UUID siteId,
        long pricedProducts,
        long onSaleProducts,
        BigDecimal averageDiscountPercent
) {
}
