package main.example.hisba_main.product.repository;

import java.util.UUID;

public interface ProductSearchCandidateView {

    UUID getId();

    String getSiteCode();

    String getSiteName();

    String getName();

    UUID getBrandId();

    String getBrand();

    String getModel();

    String getCategory();

    String getUrl();

    String getImageUrl();

    Integer getModelMatch();

    Double getNameSimilarity();
}
