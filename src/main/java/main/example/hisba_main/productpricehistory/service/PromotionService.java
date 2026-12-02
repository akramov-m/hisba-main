package main.example.hisba_main.productpricehistory.service;

import main.example.hisba_main.productpricehistory.dto.PromotionDetailsResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionFilter;
import main.example.hisba_main.productpricehistory.dto.PromotionPageResponse;

import java.util.UUID;

public interface PromotionService {

    PromotionPageResponse findActive(PromotionFilter filter);

    PromotionDetailsResponse getById(UUID promotionId);
}
