package main.example.hisba_main.productpricehistory.dto;

import main.example.hisba_main.productpricehistory.entity.Availability;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductPriceObservation(
        UUID productId,
        UUID siteId,
        UUID id,
        Instant scrapedAt,
        BigDecimal amount,
        BigDecimal oldAmount,
        BigDecimal discountPercent,
        String currency,
        Availability availability
) {

    public PriceObservation toObservation() {
        return new PriceObservation(id, scrapedAt, amount, oldAmount, discountPercent, currency, availability);
    }
}
