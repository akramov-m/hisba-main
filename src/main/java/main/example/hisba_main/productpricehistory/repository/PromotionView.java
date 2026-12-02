package main.example.hisba_main.productpricehistory.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface PromotionView {

    UUID getPromotionId();

    UUID getProductId();

    UUID getSiteId();

    Instant getStartedAt();

    Instant getLastSeenAt();

    BigDecimal getAmount();

    BigDecimal getOldAmount();

    BigDecimal getDiscountPercent();

    String getCurrency();

    String getAvailability();
}
