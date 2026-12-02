package main.example.hisba_main.productpricehistory.repository;

import java.math.BigDecimal;
import java.util.UUID;

public interface SitePromotionView {

    UUID getSiteId();

    long getPricedProducts();

    long getOnSaleProducts();

    BigDecimal getAverageDiscountPercent();
}
