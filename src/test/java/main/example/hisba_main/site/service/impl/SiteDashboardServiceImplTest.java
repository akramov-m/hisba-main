package main.example.hisba_main.site.service.impl;

import main.example.hisba_main.brand.dto.BrandResponse;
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
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.dto.SitesOverviewResponse;
import main.example.hisba_main.site.dto.SitesOverviewResponse.PromotionRank;
import main.example.hisba_main.site.service.DashboardPeriodResolver;
import main.example.hisba_main.site.service.SiteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SiteDashboardServiceImplTest {

    private static final UUID SITE_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final DashboardPeriod PERIOD = new DashboardPeriod(
            LocalDate.parse("2026-11-26"), LocalDate.parse("2026-11-28"), ZoneId.of("Asia/Tashkent"));

    private SiteService siteService;
    private BrandService brandService;
    private ProductService productService;
    private ProductPriceHistoryService priceHistoryService;
    private PromotionService promotionService;
    private SiteDashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        siteService = mock(SiteService.class);
        brandService = mock(BrandService.class);
        productService = mock(ProductService.class);
        priceHistoryService = mock(ProductPriceHistoryService.class);
        promotionService = mock(PromotionService.class);
        DashboardPeriodResolver resolver = mock(DashboardPeriodResolver.class);
        when(resolver.resolve(null, null)).thenReturn(PERIOD);
        when(siteService.existsById(SITE_ID)).thenReturn(true);
        service = new SiteDashboardServiceImpl(siteService, brandService, productService, priceHistoryService, resolver,
                Clock.fixed(NOW, ZoneOffset.UTC), promotionService);
    }

    @Test
    void dashboard_combinesCardsAndChartInOneResponse() {
        when(productService.countProducts(SITE_ID, PERIOD.start(), PERIOD.end()))
                .thenReturn(new ProductCountStats(12480, 312));
        when(productService.countBrands(SITE_ID, PERIOD.start(), PERIOD.end()))
                .thenReturn(new BrandCountStats(214, 5));
        when(priceHistoryService.getPriceSnapshot(SITE_ID, PERIOD.end()))
                .thenReturn(new PriceSnapshotStats(12480, 846, new BigDecimal("18.4321"), 1052));
        when(priceHistoryService.getPriceSnapshot(SITE_ID, PERIOD.start()))
                .thenReturn(new PriceSnapshotStats(12000, 700, new BigDecimal("15.3"), 900));
        when(priceHistoryService.countPriceChanges(SITE_ID, PERIOD.start(), PERIOD.end()))
                .thenReturn(new PriceChangeStats(1904, 1313));
        when(priceHistoryService.getDailyPromotions(SITE_ID, PERIOD.start(), PERIOD.end(), PERIOD.zone()))
                .thenReturn(List.of(new DailyPromotionStats(LocalDate.parse("2026-11-27"), 100, 20,
                        new BigDecimal("26.96"))));

        SiteDashboardResponse dashboard = service.getDashboard(SITE_ID, null, null);

        assertThat(dashboard.zone()).isEqualTo("Asia/Tashkent");
        assertThat(dashboard.products()).isEqualTo(new SiteDashboardResponse.CountWithAdded(12480, 312));
        assertThat(dashboard.onSale().count()).isEqualTo(846);
        assertThat(dashboard.onSale().sharePercent()).isEqualByComparingTo("6.8");
        assertThat(dashboard.averageDiscount().percent()).isEqualByComparingTo("18.4");
        assertThat(dashboard.averageDiscount().changePp()).isEqualByComparingTo("3.1");
        assertThat(dashboard.priceChanges()).isEqualTo(new SiteDashboardResponse.PriceChanges(3217, 1904, 1313));
        assertThat(dashboard.outOfStock().count()).isEqualTo(1052);
        assertThat(dashboard.outOfStock().sharePercent()).isEqualByComparingTo("8.4");
        assertThat(dashboard.brands()).isEqualTo(new SiteDashboardResponse.CountWithAdded(214, 5));

        assertThat(dashboard.promotions()).hasSize(3);
        assertThat(dashboard.promotions().get(0))
                .isEqualTo(new SiteDashboardResponse.PromotionDay(LocalDate.parse("2026-11-26"), 0, 0, null));
        assertThat(dashboard.promotions().get(1).onSaleProducts()).isEqualTo(20);
        assertThat(dashboard.promotions().get(1).averageDiscountPercent()).isEqualByComparingTo("27.0");
    }

    @Test
    void unknownSite_isNotFound() {
        assertThatThrownBy(() -> service.getDashboard(UUID.randomUUID(), null, null))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void averageDiscount_withoutPreviousData_hasNoChange() {
        SiteDashboardResponse.AverageDiscount discount = SiteDashboardServiceImpl.averageDiscount(
                new PriceSnapshotStats(10, 0, null, 0), new PriceSnapshotStats(0, 0, null, 0));

        assertThat(discount.percent()).isEqualByComparingTo("0");
        assertThat(discount.changePp()).isNull();
    }

    @Test
    void percent_ofEmptyTotalIsZero() {
        assertThat(SiteDashboardServiceImpl.percent(5, 0)).isEqualByComparingTo("0");
        assertThat(SiteDashboardServiceImpl.percent(1, 3)).isEqualByComparingTo("33.3");
    }

    @Test
    void overview_countsAllSitesAndPriceChangesOfLast24Hours() {
        Instant from = NOW.minusSeconds(24 * 3600);
        when(productService.countAll()).thenReturn(12480L);
        when(siteService.countAll()).thenReturn(3L);
        when(brandService.countAll()).thenReturn(214L);
        when(priceHistoryService.countAllPriceChanges(from, NOW)).thenReturn(new PriceChangeStats(40, 25));

        SitesOverviewResponse overview = service.getOverview();

        assertThat(overview.products()).isEqualTo(12480);
        assertThat(overview.sites()).isEqualTo(3);
        assertThat(overview.brands()).isEqualTo(214);
        assertThat(overview.priceChanges()).isEqualTo(new SitesOverviewResponse.PriceChanges(65, 40, 25, from, NOW));
        assertThat(overview.promotionRanking()).isEmpty();
    }

    @Test
    void overview_ranksSitesByProductsOnSale() {
        SiteResponse idea = new SiteResponse(UUID.randomUUID(), "Idea", null);
        SiteResponse alif = new SiteResponse(UUID.randomUUID(), "Alif Shop", "https://alif.uz/logo.svg");
        SiteResponse open = new SiteResponse(UUID.randomUUID(), "OpenShop", null);
        SiteResponse empty = new SiteResponse(UUID.randomUUID(), "Books", null);
        when(siteService.findAll()).thenReturn(List.of(alif, empty, idea, open));
        when(priceHistoryService.countAllPriceChanges(NOW.minusSeconds(24 * 3600), NOW))
                .thenReturn(new PriceChangeStats(0, 0));
        when(priceHistoryService.getPromotionsBySite(NOW)).thenReturn(List.of(
                new SitePromotionStats(alif.id(), 1800, 631, new BigDecimal("14.04")),
                new SitePromotionStats(open.id(), 6179, 164, new BigDecimal("14.39")),
                new SitePromotionStats(idea.id(), 1837, 164, new BigDecimal("20.00"))));

        List<PromotionRank> ranking = service.getOverview().promotionRanking();

        assertThat(ranking).extracting(PromotionRank::rank).containsExactly(1, 2, 3, 4);
        assertThat(ranking).extracting(PromotionRank::name).containsExactly("Alif Shop", "Idea", "OpenShop", "Books");
        assertThat(ranking.get(0)).isEqualTo(new PromotionRank(1, alif.id(), "Alif Shop", "https://alif.uz/logo.svg",
                631, 1800, new BigDecimal("35.1"), new BigDecimal("14.0")));
        assertThat(ranking.get(3)).isEqualTo(new PromotionRank(4, empty.id(), "Books", null, 0, 0,
                new BigDecimal("0.0"), null));
    }
    @Test
    void brandStats_combinesCountsSnapshotAndActivityPerBrand() {
        BrandResponse samsung = new BrandResponse(UUID.randomUUID(), "Samsung", "https://img/samsung.png");
        BrandResponse apple = new BrandResponse(UUID.randomUUID(), "apple", null);
        BrandResponse lg = new BrandResponse(UUID.randomUUID(), "LG", null);
        when(productService.countProductsByBrand(SITE_ID, PERIOD.start(), PERIOD.end())).thenReturn(List.of(
                new BrandProductCountStats(lg, 40, 0),
                new BrandProductCountStats(samsung, 200, 12),
                new BrandProductCountStats(apple, 40, 3)));
        when(priceHistoryService.getBrandPriceSnapshot(SITE_ID, PERIOD.end())).thenReturn(List.of(
                new BrandPriceSnapshotStats(samsung.id(), 198, 50, new BigDecimal("12.345"), 8)));
        when(priceHistoryService.getBrandPriceActivity(SITE_ID, PERIOD.start(), PERIOD.end())).thenReturn(List.of(
                new BrandPriceActivityStats(samsung.id(), 30, 20, 9)));

        SiteBrandStatsResponse response = service.getBrandStats(SITE_ID, null, null);

        assertThat(response.from()).isEqualTo(PERIOD.from());
        assertThat(response.brands()).extracting(stats -> stats.brand().name())
                .containsExactly("Samsung", "apple", "LG");
        BrandStats first = response.brands().getFirst();
        assertThat(first.products()).isEqualTo(new SiteDashboardResponse.CountWithAdded(200, 12));
        assertThat(first.onSale()).isEqualTo(new SiteDashboardResponse.CountWithShare(50, new BigDecimal("25.0")));
        assertThat(first.averageDiscountPercent()).isEqualByComparingTo("12.3");
        assertThat(first.priceChanges()).isEqualTo(new SiteDashboardResponse.PriceChanges(50, 30, 20));
        assertThat(first.promotionsStarted()).isEqualTo(9);
        assertThat(first.outOfStock()).isEqualTo(new SiteDashboardResponse.CountWithShare(8, new BigDecimal("4.0")));
        BrandStats quiet = response.brands().get(2);
        assertThat(quiet.onSale().count()).isZero();
        assertThat(quiet.averageDiscountPercent()).isNull();
        assertThat(quiet.priceChanges().total()).isZero();
    }

    @Test
    void promotionsAndBrandStats_unknownSite_isNotFound() {
        UUID unknown = UUID.randomUUID();
        assertThatThrownBy(() -> service.getBrandStats(unknown, null, null)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getPromotions(unknown, null, null, null, null))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void promotions_passPeriodBoundsToPromotionService() {
        PromotionFilter filter = new PromotionFilter(SITE_ID, null, null, null, null, 0, 20);
        PromotionPageResponse expected = new PromotionPageResponse(List.of(), 0, 20, 0, 0);
        when(promotionService.findBySite(SITE_ID, PERIOD.start(), PERIOD.end(), PromotionStatus.ACTIVE, filter))
                .thenReturn(expected);

        assertThat(service.getPromotions(SITE_ID, null, null, PromotionStatus.ACTIVE, filter)).isSameAs(expected);
    }
}
