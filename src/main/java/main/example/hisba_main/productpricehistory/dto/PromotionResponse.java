package main.example.hisba_main.productpricehistory.dto;

import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.site.dto.SiteResponse;

import java.time.Instant;
import java.util.UUID;

public record PromotionResponse(
        UUID id,
        ProductResponse product,
        SiteResponse site,
        PromotionPrice price,
        Instant startedAt,
        PromotionStatus status,
        Instant endedAt
) {
}
