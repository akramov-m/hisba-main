package main.example.hisba_main.productpricehistory.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record BrandPriceSnapshotStats(
        UUID brandId,
        long pricedProducts,
        long onSaleProducts,
        BigDecimal averageDiscountPercent,
        long outOfStockProducts
) {
}
