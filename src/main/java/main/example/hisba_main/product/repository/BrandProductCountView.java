package main.example.hisba_main.product.repository;

import java.util.UUID;

public interface BrandProductCountView {

    UUID getBrandId();

    String getName();

    String getImageUrl();

    long getTotal();

    long getAdded();
}
