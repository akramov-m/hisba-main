package main.example.hisba_main.productpricehistory.repository;

import java.time.Instant;

public interface PeriodPromotionView extends PromotionView {

    Instant getEndedAt();

    long getTotal();
}
