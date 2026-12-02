package main.example.hisba_main.productpricehistory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyPromotionStats(
        LocalDate date,
        long observedProducts,
        long onSaleProducts,
        BigDecimal averageDiscountPercent
) {
}
