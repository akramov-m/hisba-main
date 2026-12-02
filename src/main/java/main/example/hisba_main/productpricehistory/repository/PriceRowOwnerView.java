package main.example.hisba_main.productpricehistory.repository;

import java.util.UUID;

public interface PriceRowOwnerView {

    UUID getProductId();

    UUID getSiteId();
}
