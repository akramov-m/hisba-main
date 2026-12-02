package main.example.hisba_main.productpricehistory.dto;

import java.util.List;

public record PromotionPageResponse(
        List<PromotionResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
