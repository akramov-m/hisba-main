package main.example.hisba_main.productpricehistory.service.impl;

import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.productpricehistory.dto.PriceObservation;
import main.example.hisba_main.productpricehistory.dto.PromotionDetailsResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionFilter;
import main.example.hisba_main.productpricehistory.dto.PromotionPageResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionSort;
import main.example.hisba_main.productpricehistory.dto.PromotionStatus;
import main.example.hisba_main.productpricehistory.entity.Availability;
import main.example.hisba_main.productpricehistory.repository.PriceRowOwnerView;
import main.example.hisba_main.productpricehistory.repository.ProductPriceHistoryRepository;
import main.example.hisba_main.productpricehistory.repository.PeriodPromotionView;
import main.example.hisba_main.productpricehistory.repository.PromotionView;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.service.SiteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PromotionServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final UUID SITE_ID = UUID.randomUUID();
    private static final ProductResponse PRODUCT = new ProductResponse(PRODUCT_ID, "alif", "Alif Shop",
            "Samsung Galaxy A55", "Samsung", "A55", "Smartfonlar", "https://alifshop.uz/p/1", null);
    private static final SiteResponse SITE = new SiteResponse(SITE_ID, "Alif Shop", "https://alifshop.uz/logo.png");

    private ProductPriceHistoryRepository repository;
    private ProductService productService;
    private PromotionServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(ProductPriceHistoryRepository.class);
        productService = mock(ProductService.class);
        SiteService siteService = mock(SiteService.class);
        when(siteService.findAll()).thenReturn(List.of(SITE));
        when(productService.getById(PRODUCT_ID)).thenReturn(PRODUCT);
        when(productService.findResponsesByIds(any())).thenReturn(List.of(PRODUCT));
        PriceRowOwnerView owner = mock(PriceRowOwnerView.class);
        when(owner.getProductId()).thenReturn(PRODUCT_ID);
        when(owner.getSiteId()).thenReturn(SITE_ID);
        when(repository.findOwnerById(any())).thenReturn(Optional.of(owner));
        service = new PromotionServiceImpl(repository, productService, siteService, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void getById_anyRowOfTheStreak_returnsWholeActivePromotionWithPricesBefore() {
        List<PriceObservation> rows = new ArrayList<>();
        rows.add(row(150, "1000000", null, null, Availability.IN_STOCK));
        rows.add(row(20, "900000", null, null, Availability.OUT_OF_STOCK));
        rows.add(row(10, "1100000", null, null, Availability.IN_STOCK));
        rows.add(row(5, "800000", "1000000", null, Availability.IN_STOCK));
        rows.add(row(4, "750000", null, "25.00", Availability.IN_STOCK));
        rows.add(row(3, "700000", "1000000", null, Availability.IN_STOCK));
        when(repository.findObservations(PRODUCT_ID)).thenReturn(rows);

        PromotionDetailsResponse details = service.getById(rows.get(4).id());

        assertThat(details.id()).isEqualTo(rows.get(3).id());
        assertThat(details.status()).isEqualTo(PromotionStatus.ACTIVE);
        assertThat(details.endedAt()).isNull();
        assertThat(details.product()).isEqualTo(PRODUCT);
        assertThat(details.site()).isEqualTo(SITE);
        assertThat(details.startedAt()).isEqualTo(rows.get(3).scrapedAt());
        assertThat(details.firstPrice().discountPercent()).isEqualByComparingTo("20.00");
        assertThat(details.lastPrice().amount()).isEqualByComparingTo("700000");
        assertThat(details.lastPrice().discountPercent()).isEqualByComparingTo("30.00");
        assertThat(details.duringPromotion().observations()).isEqualTo(3);
        assertThat(details.duringPromotion().minAmount()).isEqualByComparingTo("700000");
        assertThat(details.duringPromotion().maxDiscountPercent()).isEqualByComparingTo("30.00");
        assertThat(details.lastPriceBeforePromotion().amount()).isEqualByComparingTo("1100000");

        assertThat(details.before30Days().observations()).isEqualTo(2);
        assertThat(details.before30Days().inStockObservations()).isEqualTo(1);
        assertThat(details.before30Days().minAmount()).isEqualByComparingTo("1100000");
        assertThat(details.before120Days().observations()).isEqualTo(2);
        assertThat(details.history()).hasSize(5);
    }

    @Test
    void getById_promotionFollowedByRegularPrice_isEnded() {
        List<PriceObservation> rows = List.of(
                row(10, "1000000", null, null, Availability.IN_STOCK),
                row(5, "800000", "1000000", null, Availability.IN_STOCK),
                row(2, "1000000", "1000000", "0", Availability.IN_STOCK));
        when(repository.findObservations(PRODUCT_ID)).thenReturn(rows);

        PromotionDetailsResponse details = service.getById(rows.get(1).id());

        assertThat(details.status()).isEqualTo(PromotionStatus.ENDED);
        assertThat(details.endedAt()).isEqualTo(rows.get(2).scrapedAt());
        assertThat(details.before120Days().averageAmount()).isEqualByComparingTo("1000000.00");
    }

    @Test
    void getById_rowNotOnSaleOrUnknown_isNotFound() {
        List<PriceObservation> rows = List.of(row(10, "1000000", null, null, Availability.IN_STOCK));
        when(repository.findObservations(PRODUCT_ID)).thenReturn(rows);

        assertThatThrownBy(() -> service.getById(rows.getFirst().id())).isInstanceOf(NotFoundException.class);
        when(repository.findOwnerById(any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getById(UUID.randomUUID())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void findActive_mapsPageAndDefaults() {
        PromotionView view = mock(PromotionView.class);
        UUID promotionId = UUID.randomUUID();
        when(view.getPromotionId()).thenReturn(promotionId);
        when(view.getProductId()).thenReturn(PRODUCT_ID);
        when(view.getSiteId()).thenReturn(SITE_ID);
        when(view.getAmount()).thenReturn(new BigDecimal("700000.00"));
        when(view.getDiscountPercent()).thenReturn(new BigDecimal("30.00"));
        when(view.getCurrency()).thenReturn("UZS");
        when(view.getAvailability()).thenReturn("IN_STOCK");
        when(repository.countActivePromotions(NOW, null, null, "", BigDecimal.ZERO)).thenReturn(45L);
        when(repository.findActivePromotions(NOW, null, null, "", BigDecimal.ZERO, "DISCOUNT", 20, 40L))
                .thenReturn(List.of(view));

        PromotionPageResponse page = service.findActive(new PromotionFilter(null, null, "  ", null, null, 2, 20));

        assertThat(page.totalElements()).isEqualTo(45);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.items()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(promotionId);
            assertThat(item.product()).isEqualTo(PRODUCT);
            assertThat(item.site()).isEqualTo(SITE);
            assertThat(item.price().availability()).isEqualTo(Availability.IN_STOCK);
            assertThat(item.status()).isEqualTo(PromotionStatus.ACTIVE);
            assertThat(item.endedAt()).isNull();
        });
    }

    @Test
    void findBySite_usesWindowTotalAndStatusFromEndedAt() {
        Instant from = NOW.minus(Duration.ofDays(30));
        Instant endedAt = NOW.minus(Duration.ofDays(2));
        PeriodPromotionView ended = periodView(endedAt, 7);
        PeriodPromotionView active = periodView(null, 7);
        when(repository.findSitePromotions(SITE_ID, from, NOW, null, "", BigDecimal.ZERO, "", "NEWEST", 20, 0L))
                .thenReturn(List.of(ended, active));

        PromotionPageResponse page = service.findBySite(SITE_ID, from, NOW, null,
                new PromotionFilter(SITE_ID, null, null, null, PromotionSort.NEWEST, 0, 20));

        assertThat(page.totalElements()).isEqualTo(7);
        assertThat(page.items()).extracting(PromotionResponse::status)
                .containsExactly(PromotionStatus.ENDED, PromotionStatus.ACTIVE);
        assertThat(page.items().getFirst().endedAt()).isEqualTo(endedAt);
        verify(repository, never()).countSitePromotions(any(), any(), any(), any(), anyString(), any(), anyString());
    }

    @Test
    void findBySite_pageAfterTheLast_countsSeparately() {
        Instant from = NOW.minus(Duration.ofDays(7));
        when(repository.findSitePromotions(SITE_ID, from, NOW, null, "", BigDecimal.ZERO, "ENDED", "DISCOUNT", 20,
                100L)).thenReturn(List.of());
        when(repository.countSitePromotions(SITE_ID, from, NOW, null, "", BigDecimal.ZERO, "ENDED")).thenReturn(12L);

        PromotionPageResponse page = service.findBySite(SITE_ID, from, NOW, PromotionStatus.ENDED,
                new PromotionFilter(SITE_ID, null, null, null, null, 5, 20));

        assertThat(page.items()).isEmpty();
        assertThat(page.totalElements()).isEqualTo(12);
        assertThat(page.totalPages()).isEqualTo(1);
    }

    @Test
    void findActive_invalidPagingOrDiscount_isBadRequest() {
        assertThatThrownBy(() -> service.findActive(filter(-1, 20, null))).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.findActive(filter(0, 101, null))).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.findActive(filter(0, 20, new BigDecimal("101"))))
                .isInstanceOf(BadRequestException.class);
        verify(repository, never()).findActivePromotions(any(), any(), any(), anyString(), any(), anyString(),
                anyInt(), anyLong());
    }

    private static PeriodPromotionView periodView(Instant endedAt, long total) {
        PeriodPromotionView view = mock(PeriodPromotionView.class);
        when(view.getPromotionId()).thenReturn(UUID.randomUUID());
        when(view.getProductId()).thenReturn(PRODUCT_ID);
        when(view.getSiteId()).thenReturn(SITE_ID);
        when(view.getAvailability()).thenReturn("IN_STOCK");
        when(view.getEndedAt()).thenReturn(endedAt);
        when(view.getTotal()).thenReturn(total);
        return view;
    }

    private static PromotionFilter filter(int page, int size, BigDecimal minDiscount) {
        return new PromotionFilter(null, null, null, minDiscount, PromotionSort.DISCOUNT, page, size);
    }

    private static PriceObservation row(int daysAgo, String amount, String oldAmount, String discount,
                                        Availability availability) {
        return new PriceObservation(UUID.randomUUID(), NOW.minus(Duration.ofDays(daysAgo)), new BigDecimal(amount),
                oldAmount == null ? null : new BigDecimal(oldAmount), discount == null ? null : new BigDecimal(discount),
                "UZS", availability);
    }
}
