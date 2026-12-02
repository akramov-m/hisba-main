package main.example.hisba_main.productpricehistory.dto;

import main.example.hisba_main.productpricehistory.entity.Availability;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public record PriceObservation(
        UUID id,
        Instant scrapedAt,
        BigDecimal amount,
        BigDecimal oldAmount,
        BigDecimal discountPercent,
        String currency,
        Availability availability
) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public BigDecimal effectiveDiscountPercent() {
        if (discountPercent != null && discountPercent.signum() > 0) {
            return discountPercent;
        }
        if (oldAmount != null && oldAmount.compareTo(amount) > 0) {
            return oldAmount.subtract(amount).multiply(HUNDRED).divide(oldAmount, 2, RoundingMode.HALF_UP);
        }
        return null;
    }

    public boolean onSale() {
        return effectiveDiscountPercent() != null;
    }

    public boolean inStock() {
        return availability != Availability.OUT_OF_STOCK;
    }
}
