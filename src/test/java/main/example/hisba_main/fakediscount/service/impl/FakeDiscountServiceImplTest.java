package main.example.hisba_main.fakediscount.service.impl;

import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.ConflictException;
import main.example.hisba_main.fakediscount.dto.FakeDiscountCreateRequest;
import main.example.hisba_main.fakediscount.dto.FakeDiscountFilter;
import main.example.hisba_main.fakediscount.dto.FakeDiscountResponse;
import main.example.hisba_main.fakediscount.dto.WarningPromotionMessage;
import main.example.hisba_main.fakediscount.dto.WarningSentResponse;
import main.example.hisba_main.fakediscount.entity.FakeDiscount;
import main.example.hisba_main.fakediscount.entity.FakeDiscountStatus;
import main.example.hisba_main.fakediscount.entity.FakeDiscountType;
import main.example.hisba_main.fakediscount.mapper.FakeDiscountMapper;
import main.example.hisba_main.fakediscount.producer.WarningPromotionProducer;
import main.example.hisba_main.fakediscount.repository.FakeDiscountRepository;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.entity.Product;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import main.example.hisba_main.productpricehistory.service.PromotionService;
import main.example.hisba_main.productpricehistory.dto.PromotionDetailsResponse;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.entity.Site;
import main.example.hisba_main.site.service.SiteService;
import main.example.hisba_main.user.dto.UserResponse;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.entity.User;
import main.example.hisba_main.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FakeDiscountServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-03T01:00:00Z");
    private static final UUID SITE_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final UUID REVIEWER_ID = UUID.randomUUID();

    private FakeDiscountRepository repository;
    private UserService userService;
    private PromotionService promotionService;
    private WarningPromotionProducer producer;
    private FakeDiscountServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(FakeDiscountRepository.class);
        ProductPriceHistoryService priceHistoryService = mock(ProductPriceHistoryService.class);
        ProductService productService = mock(ProductService.class);
        SiteService siteService = mock(SiteService.class);
        userService = mock(UserService.class);
        promotionService = mock(PromotionService.class);
        producer = mock(WarningPromotionProducer.class);

        Product product = mock(Product.class);
        when(product.getId()).thenReturn(PRODUCT_ID);
        Site site = mock(Site.class);
        when(site.getId()).thenReturn(SITE_ID);
        User reviewer = mock(User.class);
        when(reviewer.getId()).thenReturn(REVIEWER_ID);
        when(productService.getReference(PRODUCT_ID)).thenReturn(product);
        when(siteService.getReference(SITE_ID)).thenReturn(site);
        when(userService.getReference(REVIEWER_ID)).thenReturn(reviewer);
        when(priceHistoryService.getReference(any())).thenAnswer(invocation -> {
            ProductPriceHistory row = mock(ProductPriceHistory.class);
            when(row.getId()).thenReturn(invocation.getArgument(0));
            return row;
        });
        when(productService.findResponsesByIds(any())).thenReturn(List.of(new ProductResponse(PRODUCT_ID, "idea",
                "Idea", "Smartfon", "Samsung", "A55", "Smartfonlar", null, null)));
        when(siteService.findAll()).thenReturn(List.of(new SiteResponse(SITE_ID, "Idea", null)));
        when(userService.getById(REVIEWER_ID))
                .thenReturn(new UserResponse(REVIEWER_ID, "xodim@raqobat.uz", "Xodim", Role.EMPLOYEE));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service = new FakeDiscountServiceImpl(repository, new FakeDiscountMapper(), mock(FakeDiscountDetector.class),
                priceHistoryService, productService, siteService, userService, Clock.fixed(NOW, ZoneOffset.UTC),
                null, promotionService, producer);
    }

    @Test
    void record_noOpenCase_createsNewCase() {
        when(repository.findByProductIdAndStatus(PRODUCT_ID, FakeDiscountStatus.NEW)).thenReturn(Optional.empty());

        assertThat(service.record(SITE_ID, PRODUCT_ID, finding(Instant.parse("2026-12-01T07:40:00Z")))).isTrue();

        ArgumentCaptor<FakeDiscount> saved = ArgumentCaptor.forClass(FakeDiscount.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(FakeDiscountStatus.NEW);
        assertThat(saved.getValue().getDetectionsCount()).isEqualTo(1);
        assertThat(saved.getValue().getDetectedAt()).isEqualTo(NOW);
    }

    @Test
    void record_openCaseExists_updatesItInsteadOfAddingARow() {
        Instant first = Instant.parse("2026-11-20T07:40:00Z");
        Instant second = Instant.parse("2026-12-01T07:40:00Z");
        FakeDiscount open = newCase(first);
        when(repository.findLastPromotionStartedAt(PRODUCT_ID)).thenReturn(Optional.of(first));
        when(repository.findByProductIdAndStatus(PRODUCT_ID, FakeDiscountStatus.NEW)).thenReturn(Optional.of(open));

        assertThat(service.record(SITE_ID, PRODUCT_ID, finding(second))).isFalse();

        verify(repository).saveAndFlush(open);
        assertThat(open.getDetectionsCount()).isEqualTo(2);
        assertThat(open.getFirstPromotionStartedAt()).isEqualTo(first);
        assertThat(open.getPromotionStartedAt()).isEqualTo(second);
    }

    @Test
    void record_promotionAlreadyRecorded_isSkipped() {
        Instant recorded = Instant.parse("2026-12-01T07:40:00Z");
        when(repository.findLastPromotionStartedAt(PRODUCT_ID)).thenReturn(Optional.of(recorded));

        assertThat(service.record(SITE_ID, PRODUCT_ID, finding(recorded))).isFalse();
        assertThat(service.record(SITE_ID, PRODUCT_ID, finding(recorded.minusSeconds(86_400)))).isFalse();
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void markReviewed_setsReviewerTimeAndNote_onlyOnce() {
        FakeDiscount fakeDiscount = newCase(Instant.parse("2026-12-01T07:40:00Z"));
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(fakeDiscount));

        FakeDiscountResponse response = service.markReviewed(id, REVIEWER_ID, "  Sotuvchiga xat yuborildi ");

        assertThat(response.status()).isEqualTo(FakeDiscountStatus.REVIEWED);
        assertThat(response.types()).containsExactly(FakeDiscountType.PRICE_RAISED_BEFORE_DISCOUNT);
        assertThat(response.review().reviewedAt()).isEqualTo(NOW);
        assertThat(response.review().reviewedBy().id()).isEqualTo(REVIEWER_ID);
        assertThat(response.review().note()).isEqualTo("Sotuvchiga xat yuborildi");
        assertThatThrownBy(() -> service.markReviewed(id, REVIEWER_ID, null)).isInstanceOf(ConflictException.class);
    }

    @Test
    void sendWarning_publishesCaseWithPromotionDetailsAndSender() {
        FakeDiscount fakeDiscount = newCase(Instant.parse("2026-12-01T07:40:00Z"));
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(fakeDiscount));
        PromotionDetailsResponse promotion = mock(PromotionDetailsResponse.class);
        when(promotionService.getById(fakeDiscount.getPromotion().getId())).thenReturn(promotion);
        when(producer.send(any())).thenReturn("warning-promotion");

        WarningSentResponse response = service.sendWarning(id, REVIEWER_ID);

        ArgumentCaptor<WarningPromotionMessage> sent = ArgumentCaptor.forClass(WarningPromotionMessage.class);
        verify(producer).send(sent.capture());
        WarningPromotionMessage message = sent.getValue();
        assertThat(message.schemaVersion()).isEqualTo(1);
        assertThat(message.sentAt()).isEqualTo(NOW);
        assertThat(message.sentBy().id()).isEqualTo(REVIEWER_ID);
        assertThat(message.fakeDiscount().product().id()).isEqualTo(PRODUCT_ID);
        assertThat(message.promotion()).isSameAs(promotion);
        assertThat(response.messageId()).isEqualTo(message.messageId());
        assertThat(response.topic()).isEqualTo("warning-promotion");
    }

    @Test
    void findAll_invalidSize_isBadRequest() {
        assertThatThrownBy(() -> service.findAll(new FakeDiscountFilter(null, null, null, 0, 101)))
                .isInstanceOf(BadRequestException.class);
    }

    private FakeDiscount newCase(Instant promotionStartedAt) {
        FakeDiscountMapper mapper = new FakeDiscountMapper();
        ProductPriceHistory promotion = mock(ProductPriceHistory.class);
        when(promotion.getId()).thenReturn(UUID.randomUUID());
        return mapper.toEntity(finding(promotionStartedAt), mockProduct(), mockSite(), promotion,
                NOW.minusSeconds(3600));
    }

    private static Product mockProduct() {
        Product product = mock(Product.class);
        when(product.getId()).thenReturn(PRODUCT_ID);
        return product;
    }

    private static Site mockSite() {
        Site site = mock(Site.class);
        when(site.getId()).thenReturn(SITE_ID);
        return site;
    }

    private static FakeDiscountCreateRequest finding(Instant promotionStartedAt) {
        return new FakeDiscountCreateRequest(UUID.randomUUID(), true, false, promotionStartedAt,
                new BigDecimal("1000000.00"), new BigDecimal("1500000.00"), new BigDecimal("33.33"),
                BigDecimal.ZERO, new BigDecimal("1000000.00"), new BigDecimal("1500000.00"),
                new BigDecimal("1000000.00"), new BigDecimal("1500000.00"), new BigDecimal("50.00"),
                promotionStartedAt.minusSeconds(864_000), 30, "UZS");
    }
}
