package main.example.hisba_main.fakediscount.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FakeDiscountCreateRequest(
        UUID promotionId,
        boolean priceRaisedBeforeDiscount,
        boolean inflatedOldPrice,
        Instant promotionStartedAt,
        BigDecimal promotionAmount,
        BigDecimal claimedOldAmount,
        BigDecimal claimedDiscountPercent,
        BigDecimal realDiscountPercent,
        BigDecimal lowestPriceBefore,
        BigDecimal highestPriceBefore,
        BigDecimal priceBeforeRaise,
        BigDecimal raisedPrice,
        BigDecimal raisePercent,
        Instant raisedAt,
        int observationsBefore,
        String currency
) {
}
