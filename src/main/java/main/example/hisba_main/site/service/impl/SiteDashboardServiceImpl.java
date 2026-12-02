package main.example.hisba_main.site.service.impl;

import lombok.RequiredArgsConstructor;
import main.example.hisba_main.brand.service.BrandService;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.product.dto.BrandCountStats;
import main.example.hisba_main.product.dto.BrandProductCountStats;
import main.example.hisba_main.product.dto.ProductCountStats;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.productpricehistory.dto.BrandPriceActivityStats;
import main.example.hisba_main.productpricehistory.dto.BrandPriceSnapshotStats;
import main.example.hisba_main.productpricehistory.dto.DailyPromotionStats;
import main.example.hisba_main.productpricehistory.dto.PriceChangeStats;
import main.example.hisba_main.productpricehistory.dto.PriceSnapshotStats;
import main.example.hisba_main.productpricehistory.dto.PromotionFilter;
import main.example.hisba_main.productpricehistory.dto.PromotionPageResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionStatus;
import main.example.hisba_main.productpricehistory.dto.SitePromotionStats;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import main.example.hisba_main.productpricehistory.service.PromotionService;
import main.example.hisba_main.site.dto.DashboardPeriod;
import main.example.hisba_main.site.dto.SiteBrandStatsResponse;
import main.example.hisba_main.site.dto.SiteBrandStatsResponse.BrandStats;
import main.example.hisba_main.site.dto.SiteDashboardResponse;
import main.example.hisba_main.site.dto.SiteDashboardResponse.AverageDiscount;
import main.example.hisba_main.site.dto.SiteDashboardResponse.CountWithAdded;
import main.example.hisba_main.site.dto.SiteDashboardResponse.CountWithShare;
import main.example.hisba_main.site.dto.SiteDashboardResponse.PriceChanges;
import main.example.hisba_main.site.dto.SiteDashboardResponse.PromotionDay;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.dto.SitesOverviewResponse;
import main.example.hisba_main.site.dto.SitesOverviewResponse.PromotionRank;
import main.example.hisba_main.site.service.DashboardPeriodResolver;
import main.example.hisba_main.site.service.SiteDashboardService;
import main.example.hisba_main.site.service.SiteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SiteDashboardServiceImpl implements SiteDashboardService {

    static final int PERCENT_SCALE = 1;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    static final Duration PRICE_CHANGES_WINDOW = Duration.ofHours(24);
    private static final Comparator<PromotionRank> PROMOTION_ORDER = Comparator
            .comparingLong(PromotionRank::onSaleProducts).reversed()
            .thenComparing(PromotionRank::averageDiscountPercent, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(PromotionRank::name, String.CASE_INSENSITIVE_ORDER);
    private static final Comparator<BrandStats> BRAND_ORDER = Comparator
            .comparingLong((BrandStats stats) -> stats.products().total()).reversed()
            .thenComparing(stats -> stats.brand().name(), String.CASE_INSENSITIVE_ORDER);

    private final SiteService siteService;
    private final BrandService brandService;
    private final ProductService productService;
    private final ProductPriceHistoryService productPriceHistoryService;
    private final DashboardPeriodResolver periodResolver;
    private final Clock clock;
    private final PromotionService promotionService;

    @Override
    public SiteDashboardResponse getDashboard(UUID siteId, LocalDate from, LocalDate to) {
        requireSite(siteId);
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

    @Override
    public PromotionPageResponse getPromotions(UUID siteId, LocalDate from, LocalDate to, PromotionStatus status,
                                               PromotionFilter filter) {
        requireSite(siteId);
        DashboardPeriod period = periodResolver.resolve(from, to);
        return promotionService.findBySite(siteId, period.start(), period.end(), status, filter);
    }

    @Override
    public SiteBrandStatsResponse getBrandStats(UUID siteId, LocalDate from, LocalDate to) {
        requireSite(siteId);
        DashboardPeriod period = periodResolver.resolve(from, to);
        return new SiteBrandStatsResponse(siteId, period.from(), period.to(), period.zone().getId(),
                brandStats(productService.countProductsByBrand(siteId, period.start(), period.end()),
                        productPriceHistoryService.getBrandPriceSnapshot(siteId, period.end()),
                        productPriceHistoryService.getBrandPriceActivity(siteId, period.start(), period.end())));
    }

    static List<BrandStats> brandStats(List<BrandProductCountStats> products, List<BrandPriceSnapshotStats> snapshots,
                                       List<BrandPriceActivityStats> activities) {
        Map<UUID, BrandPriceSnapshotStats> snapshotByBrand = snapshots.stream()
                .collect(Collectors.toMap(BrandPriceSnapshotStats::brandId, Function.identity()));
        Map<UUID, BrandPriceActivityStats> activityByBrand = activities.stream()
                .collect(Collectors.toMap(BrandPriceActivityStats::brandId, Function.identity()));
        return products.stream()
                .map(count -> toBrandStats(count, snapshotByBrand.get(count.brand().id()),
                        activityByBrand.get(count.brand().id())))
                .sorted(BRAND_ORDER)
                .toList();
    }

    private static BrandStats toBrandStats(BrandProductCountStats count, BrandPriceSnapshotStats snapshot,
                                           BrandPriceActivityStats activity) {
        long onSale = snapshot == null ? 0 : snapshot.onSaleProducts();
        long outOfStock = snapshot == null ? 0 : snapshot.outOfStockProducts();
        BigDecimal average = snapshot == null || snapshot.averageDiscountPercent() == null ? null
                : round(snapshot.averageDiscountPercent());
        long up = activity == null ? 0 : activity.up();
        long down = activity == null ? 0 : activity.down();
        return new BrandStats(
                count.brand(),
                new CountWithAdded(count.total(), count.added()),
                new CountWithShare(onSale, percent(onSale, count.total())),
                average,
                new PriceChanges(up + down, up, down),
                activity == null ? 0 : activity.promotionsStarted(),
                new CountWithShare(outOfStock, percent(outOfStock, count.total())));
    }

    private void requireSite(UUID siteId) {
        if (!siteService.existsById(siteId)) {
            throw new NotFoundException("Site not found: " + siteId);
        }
    }

    @Override
    public SitesOverviewResponse getOverview() {
        Instant to = clock.instant();
        Instant from = to.minus(PRICE_CHANGES_WINDOW);
        PriceChangeStats changes = productPriceHistoryService.countAllPriceChanges(from, to);
        return new SitesOverviewResponse(
                productService.countAll(),
                siteService.countAll(),
                brandService.countAll(),
                new SitesOverviewResponse.PriceChanges(changes.total(), changes.up(), changes.down(), from, to),
                promotionRanking(siteService.findAll(), productPriceHistoryService.getPromotionsBySite(to)));
    }

    static List<PromotionRank> promotionRanking(List<SiteResponse> sites, List<SitePromotionStats> stats) {
        Map<UUID, SitePromotionStats> statsBySite = stats.stream()
                .collect(Collectors.toMap(SitePromotionStats::siteId, Function.identity()));
        List<PromotionRank> unranked = sites.stream()
                .map(site -> toRank(site, statsBySite.get(site.id())))
                .sorted(PROMOTION_ORDER)
                .toList();
        return IntStream.range(0, unranked.size())
                .mapToObj(i -> withRank(unranked.get(i), i + 1))
                .toList();
    }

    private static PromotionRank toRank(SiteResponse site, SitePromotionStats stats) {
        if (stats == null) {
            return new PromotionRank(0, site.id(), site.name(), site.logoUrl(), 0, 0,
                    BigDecimal.ZERO.setScale(PERCENT_SCALE), null);
        }
        BigDecimal average = stats.averageDiscountPercent() == null ? null : round(stats.averageDiscountPercent());
        return new PromotionRank(0, site.id(), site.name(), site.logoUrl(), stats.onSaleProducts(),
                stats.pricedProducts(), percent(stats.onSaleProducts(), stats.pricedProducts()), average);
    }

    private static PromotionRank withRank(PromotionRank r, int rank) {
        return new PromotionRank(rank, r.siteId(), r.name(), r.logoUrl(), r.onSaleProducts(), r.pricedProducts(),
                r.sharePercent(), r.averageDiscountPercent());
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
