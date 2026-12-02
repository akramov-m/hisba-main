package main.example.hisba_main.productpricehistory.dto;

import main.example.hisba_main.productpricehistory.entity.Availability;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductPriceHistoryItem(
        Instant scrapedAt,
        BigDecimal amount,
        BigDecimal oldAmount,
        BigDecimal discountPercent,
        String currency,
        Availability availability
) {
}
