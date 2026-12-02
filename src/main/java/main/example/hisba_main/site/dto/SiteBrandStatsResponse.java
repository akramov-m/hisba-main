package main.example.hisba_main.site.dto;

import main.example.hisba_main.brand.dto.BrandResponse;
import main.example.hisba_main.site.dto.SiteDashboardResponse.CountWithAdded;
import main.example.hisba_main.site.dto.SiteDashboardResponse.CountWithShare;
import main.example.hisba_main.site.dto.SiteDashboardResponse.PriceChanges;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record SiteBrandStatsResponse(
        UUID siteId,
        LocalDate from,
        LocalDate to,
        String zone,
        List<BrandStats> brands
) {

    public record BrandStats(
            BrandResponse brand,
            CountWithAdded products,
            CountWithShare onSale,
            BigDecimal averageDiscountPercent,
            PriceChanges priceChanges,
            long promotionsStarted,
            CountWithShare outOfStock
    ) {
    }
}
