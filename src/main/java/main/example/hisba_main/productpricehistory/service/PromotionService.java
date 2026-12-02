package main.example.hisba_main.productpricehistory.service;

import main.example.hisba_main.productpricehistory.dto.PromotionDetailsResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionFilter;
import main.example.hisba_main.productpricehistory.dto.PromotionPageResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionStatus;

import java.time.Instant;
import java.util.UUID;

public interface PromotionService {

    PromotionPageResponse findActive(PromotionFilter filter);

    PromotionPageResponse findBySite(UUID siteId, Instant from, Instant to, PromotionStatus status,
                                     PromotionFilter filter);

    PromotionDetailsResponse getById(UUID promotionId);
}
