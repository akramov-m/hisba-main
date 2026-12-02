package main.example.hisba_main.productpricehistory.repository;

import java.math.BigDecimal;

public interface PriceSnapshotView {

    long getPricedProducts();

    long getOnSaleProducts();

    BigDecimal getAverageDiscountPercent();

    long getOutOfStockProducts();
}
