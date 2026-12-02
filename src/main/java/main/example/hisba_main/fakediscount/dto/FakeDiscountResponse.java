package main.example.hisba_main.fakediscount.dto;

import main.example.hisba_main.fakediscount.entity.FakeDiscountStatus;
import main.example.hisba_main.fakediscount.entity.FakeDiscountType;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.user.dto.UserResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record FakeDiscountResponse(
        UUID id,
        FakeDiscountStatus status,
        List<FakeDiscountType> types,
        ProductResponse product,
        SiteResponse site,
        Evidence evidence,
        int detectionsCount,
        Instant firstPromotionStartedAt,
        Instant detectedAt,
        Instant lastDetectedAt,
        Review review
) {

    public record Evidence(
            UUID promotionId,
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

    public record Review(
            Instant reviewedAt,
            UserResponse reviewedBy,
            String note
    ) {
    }
}
