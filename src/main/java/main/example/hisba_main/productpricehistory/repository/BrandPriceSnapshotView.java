package main.example.hisba_main.productpricehistory.repository;

import java.math.BigDecimal;
import java.util.UUID;

public interface BrandPriceSnapshotView {

    UUID getBrandId();

    long getPricedProducts();

    long getOnSaleProducts();

    BigDecimal getAverageDiscountPercent();

    long getOutOfStockProducts();
}
