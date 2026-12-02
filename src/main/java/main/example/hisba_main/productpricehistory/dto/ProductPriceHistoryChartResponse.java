package main.example.hisba_main.productpricehistory.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProductPriceHistoryChartResponse(
        UUID productId,
        String currency,
        Instant from,
        Instant to,
        List<ProductPriceHistorySeries> series
) {
}
