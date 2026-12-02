package main.example.hisba_main.productpricehistory.dto;

import java.util.List;
import java.util.UUID;

public record ProductPriceHistorySeries(
        UUID id,
        String name,
        List<ProductPriceHistoryPoint> points
) {
}
