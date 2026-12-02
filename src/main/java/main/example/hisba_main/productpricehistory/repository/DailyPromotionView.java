package main.example.hisba_main.productpricehistory.repository;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface DailyPromotionView {

    LocalDate getDay();

    long getObservedProducts();

    long getOnSaleProducts();

    BigDecimal getAverageDiscountPercent();
}
