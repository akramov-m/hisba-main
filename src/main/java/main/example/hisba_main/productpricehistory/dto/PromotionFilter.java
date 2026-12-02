package main.example.hisba_main.productpricehistory.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record PromotionFilter(
        UUID siteId,
        UUID brandId,
        String q,
        BigDecimal minDiscount,
        PromotionSort sort,
        int page,
        int size
) {
}
