package main.example.hisba_main.site.service.impl;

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
import main.example.hisba_main.site.service.DashboardPeriodResolver;
import main.example.hisba_main.site.service.SiteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SiteDashboardServiceImplTest {

    private static final UUID SITE_ID = UUID.randomUUID();
    private static final DashboardPeriod PERIOD = new DashboardPeriod(
            LocalDate.parse("2026-11-26"), LocalDate.parse("2026-11-28"), ZoneId.of("Asia/Tashkent"));

    private ProductService productService;
    private ProductPriceHistoryService priceHistoryService;
    private SiteDashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        SiteService siteService = mock(SiteService.class);
        productService = mock(ProductService.class);
        priceHistoryService = mock(ProductPriceHistoryService.class);
        DashboardPeriodResolver resolver = mock(DashboardPeriodResolver.class);
        when(resolver.resolve(null, null)).thenReturn(PERIOD);
        when(siteService.existsById(SITE_ID)).thenReturn(true);
        service = new SiteDashboardServiceImpl(siteService, productService, priceHistoryService, resolver);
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
}
