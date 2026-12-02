package main.example.hisba_main.site.service.impl;

import lombok.RequiredArgsConstructor;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.product.dto.BrandCountStats;
import main.example.hisba_main.product.dto.ProductCountStats;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.productpricehistory.dto.DailyPromotionStats;
import main.example.hisba_main.productpricehistory.dto.PriceChangeStats;
import main.example.hisba_main.productpricehistory.dto.PriceSnapshotStats;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import main.example.hisba_main.site.dto.DashboardPeriod;
import main.example.hisba_main.site.dto.SiteDashboardResponse;
import main.example.hisba_main.site.dto.SiteDashboardResponse.AverageDiscount;
import main.example.hisba_main.site.dto.SiteDashboardResponse.CountWithAdded;
import main.example.hisba_main.site.dto.SiteDashboardResponse.CountWithShare;
import main.example.hisba_main.site.dto.SiteDashboardResponse.PriceChanges;
import main.example.hisba_main.site.dto.SiteDashboardResponse.PromotionDay;
import main.example.hisba_main.site.service.DashboardPeriodResolver;
import main.example.hisba_main.site.service.SiteDashboardService;
import main.example.hisba_main.site.service.SiteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SiteDashboardServiceImpl implements SiteDashboardService {

    static final int PERCENT_SCALE = 1;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final SiteService siteService;
    private final ProductService productService;
    private final ProductPriceHistoryService productPriceHistoryService;
    private final DashboardPeriodResolver periodResolver;

    @Override
    public SiteDashboardResponse getDashboard(UUID siteId, LocalDate from, LocalDate to) {
        if (!siteService.existsById(siteId)) {
            throw new NotFoundException("Site not found: " + siteId);
        }
        DashboardPeriod period = periodResolver.resolve(from, to);

        ProductCountStats products = productService.countProducts(siteId, period.start(), period.end());
        BrandCountStats brands = productService.countBrands(siteId, period.start(), period.end());
        PriceSnapshotStats current = productPriceHistoryService.getPriceSnapshot(siteId, period.end());
        PriceSnapshotStats previous = productPriceHistoryService.getPriceSnapshot(siteId, period.start());
        PriceChangeStats changes = productPriceHistoryService.countPriceChanges(siteId, period.start(), period.end());
        List<DailyPromotionStats> daily =
                productPriceHistoryService.getDailyPromotions(siteId, period.start(), period.end(), period.zone());

        return new SiteDashboardResponse(
                siteId,
                period.from(),
                period.to(),
                period.zone().getId(),
                new CountWithAdded(products.total(), products.added()),
                new CountWithShare(current.onSaleProducts(), percent(current.onSaleProducts(), products.total())),
                averageDiscount(current, previous),
                new PriceChanges(changes.total(), changes.up(), changes.down()),
                new CountWithShare(current.outOfStockProducts(), percent(current.outOfStockProducts(), products.total())),
                new CountWithAdded(brands.total(), brands.added()),
                promotionDays(period, daily));
    }

    static List<PromotionDay> promotionDays(DashboardPeriod period, List<DailyPromotionStats> daily) {
        Map<LocalDate, DailyPromotionStats> statsByDate = daily.stream()
                .collect(Collectors.toMap(DailyPromotionStats::date, Function.identity()));
        return period.dates().stream()
                .map(date -> toDay(date, statsByDate.get(date)))
                .toList();
    }

    static AverageDiscount averageDiscount(PriceSnapshotStats current, PriceSnapshotStats previous) {
        BigDecimal currentPercent = orZero(current.averageDiscountPercent());
        BigDecimal changePp = previous.pricedProducts() == 0
                ? null
                : round(currentPercent.subtract(orZero(previous.averageDiscountPercent())));
        return new AverageDiscount(round(currentPercent), changePp);
    }

    static PromotionDay toDay(LocalDate date, DailyPromotionStats stats) {
        if (stats == null) {
            return new PromotionDay(date, 0, 0, null);
        }
        BigDecimal average = stats.averageDiscountPercent() == null ? null : round(stats.averageDiscountPercent());
        return new PromotionDay(date, stats.observedProducts(), stats.onSaleProducts(), average);
    }

    static BigDecimal percent(long part, long total) {
        if (total == 0) {
            return BigDecimal.ZERO.setScale(PERCENT_SCALE);
        }
        return BigDecimal.valueOf(part).multiply(HUNDRED)
                .divide(BigDecimal.valueOf(total), PERCENT_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal round(BigDecimal value) {
        return value.setScale(PERCENT_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
