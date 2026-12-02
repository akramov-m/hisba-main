package main.example.hisba_main.productpricehistory.dto;

import java.math.BigDecimal;

public record PriceSnapshotStats(
        long pricedProducts,
        long onSaleProducts,
        BigDecimal averageDiscountPercent,
        long outOfStockProducts
) {
}
