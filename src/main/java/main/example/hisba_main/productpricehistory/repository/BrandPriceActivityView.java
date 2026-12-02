package main.example.hisba_main.productpricehistory.repository;

import java.util.UUID;

public interface BrandPriceActivityView {

    UUID getBrandId();

    long getUp();

    long getDown();

    long getPromotionsStarted();
}
