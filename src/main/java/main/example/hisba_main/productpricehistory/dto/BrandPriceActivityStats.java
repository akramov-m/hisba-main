package main.example.hisba_main.productpricehistory.dto;

import java.util.UUID;

public record BrandPriceActivityStats(
        UUID brandId,
        long up,
        long down,
        long promotionsStarted
) {
}
