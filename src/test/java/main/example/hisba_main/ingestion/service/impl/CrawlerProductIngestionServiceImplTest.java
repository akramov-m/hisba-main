package main.example.hisba_main.ingestion.service.impl;

import main.example.hisba_main.brand.service.BrandService;
import main.example.hisba_main.fakediscount.service.FakeDiscountService;
import main.example.hisba_main.ingestion.dto.CrawlerProductMessage;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import main.example.hisba_main.site.service.SiteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CrawlerProductIngestionServiceImplTest {

    private static final Instant SCRAPED_AT = Instant.parse("2026-11-26T22:00:00Z");
    private static final UUID SITE_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final UUID BRAND_ID = UUID.randomUUID();

    private static final String SITE_JSON = """
            "site":{"code":"openshop","name":"OpenShop","url":"https://openshop.uz/"}""";
    private static final String PRODUCT_JSON = """
            "product":{"externalId":"111799","name":"Zalman Z10 DS","model":"Z10 DS","brand":"Zalman",
                       "brandImageUrl":"https://openshop.uz/brands/zalman.png",
                       "category":"Корпуса","url":"https://openshop.uz/shop/product/111799",
                       "attributes":{"top_category":"Компьютерная техника"}}""";
    private static final String PRICE_JSON = """
            "price":{"amount":"1126000","oldAmount":"2616000","discountPercent":"56.96",
                     "currency":"UZS","availability":"in_stock"}""";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private SiteService siteService;
    private BrandService brandService;
    private ProductService productService;
    private ProductPriceHistoryService priceHistoryService;
    private FakeDiscountService fakeDiscountService;
    private CrawlerProductIngestionServiceImpl service;

    @BeforeEach
    void setUp() {
        siteService = mock(SiteService.class);
        brandService = mock(BrandService.class);
        when(brandService.findIdByName("Zalman")).thenReturn(Optional.of(BRAND_ID));
        productService = mock(ProductService.class);
        priceHistoryService = mock(ProductPriceHistoryService.class);
        fakeDiscountService = mock(FakeDiscountService.class);
        service = new CrawlerProductIngestionServiceImpl(siteService, brandService, productService, priceHistoryService,
                fakeDiscountService);
    }

    private CrawlerProductMessage message(String... parts) {
        return jsonMapper.readValue("{" + String.join(",", parts) + "}", CrawlerProductMessage.class);
    }

    private CrawlerProductMessage fullMessage() {
        return message("\"schemaVersion\":1", "\"scrapedAt\":\"2026-11-26T22:00:00Z\"", SITE_JSON, PRODUCT_JSON, PRICE_JSON);
    }

    @Test
    void existingSiteAndProduct_createsOnlyPriceHistory() {
        CrawlerProductMessage message = fullMessage();
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.of(SITE_ID));
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.of(PRODUCT_ID));

        service.ingest(message);

        verify(siteService, never()).create(any());
        verify(productService, never()).create(any(), any(), any(), any());
        verify(priceHistoryService).create(PRODUCT_ID, message.price(), SCRAPED_AT);
    }

    @Test
    void newPriceRow_checksLatestPromotionForFakeDiscount() {
        CrawlerProductMessage message = fullMessage();
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.of(SITE_ID));
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.of(PRODUCT_ID));
        when(priceHistoryService.create(PRODUCT_ID, message.price(), SCRAPED_AT)).thenReturn(true);

        service.ingest(message);

        verify(fakeDiscountService).checkLatestPromotion(SITE_ID, PRODUCT_ID);
    }

    @Test
    void duplicatePriceRow_doesNotCheckFakeDiscount() {
        CrawlerProductMessage message = fullMessage();
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.of(SITE_ID));
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.of(PRODUCT_ID));
        when(priceHistoryService.create(PRODUCT_ID, message.price(), SCRAPED_AT)).thenReturn(false);

        service.ingest(message);

        verify(fakeDiscountService, never()).checkLatestPromotion(any(), any());
    }

    @Test
    void unknownSite_passesDtosToSiteThenProductThenPriceHistoryServices() {
        CrawlerProductMessage message = fullMessage();
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.empty());
        when(siteService.create(message.site())).thenReturn(SITE_ID);
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.empty());
        when(productService.create(SITE_ID, BRAND_ID, message.product(), SCRAPED_AT)).thenReturn(PRODUCT_ID);

        service.ingest(message);

        verify(siteService).create(message.site());
        verify(productService).create(SITE_ID, BRAND_ID, message.product(), SCRAPED_AT);
        verify(priceHistoryService).create(PRODUCT_ID, message.price(), SCRAPED_AT);
    }

    @Test
    void existingSiteUnknownProduct_createsProductOnThatSite() {
        CrawlerProductMessage message = fullMessage();
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.of(SITE_ID));
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.empty());
        when(productService.create(SITE_ID, BRAND_ID, message.product(), SCRAPED_AT)).thenReturn(PRODUCT_ID);

        service.ingest(message);

        verify(siteService, never()).create(any());
        verify(productService).create(SITE_ID, BRAND_ID, message.product(), SCRAPED_AT);
        verify(priceHistoryService).create(PRODUCT_ID, message.price(), SCRAPED_AT);
    }

    @Test
    void missingScrapedAt_skipsWithoutLookingUpAnything() {
        service.ingest(message("\"schemaVersion\":1", SITE_JSON, PRODUCT_JSON, PRICE_JSON));

        verify(siteService, never()).findIdByCode(any());
        verify(priceHistoryService, never()).create(any(), any(), any());
    }

    @Test
    void missingPrice_createsProductButNoPriceHistory() {
        CrawlerProductMessage message =
                message("\"schemaVersion\":1", "\"scrapedAt\":\"2026-11-26T22:00:00Z\"", SITE_JSON, PRODUCT_JSON);
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.of(SITE_ID));
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.empty());
        when(productService.create(eq(SITE_ID), any(), any(), eq(SCRAPED_AT))).thenReturn(PRODUCT_ID);

        service.ingest(message);

        verify(productService).create(eq(SITE_ID), any(), any(), eq(SCRAPED_AT));
        verify(priceHistoryService, never()).create(any(), any(), any());
    }

    @Test
    void invalidPrice_skipsWholeMessage() {
        String badPrice = """
                "price":{"amount":"1126000.555","currency":"UZS"}""";
        service.ingest(message("\"schemaVersion\":1", "\"scrapedAt\":\"2026-11-26T22:00:00Z\"",
                SITE_JSON, PRODUCT_JSON, badPrice));

        verify(siteService, never()).findIdByCode(any());
        verify(siteService, never()).create(any());
        verify(productService, never()).create(any(), any(), any(), any());
        verify(priceHistoryService, never()).create(any(), any(), any());
    }

    @Test
    void unknownBrand_createsBrandAndLinksItToNewProduct() {
        CrawlerProductMessage message = fullMessage();
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.of(SITE_ID));
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.empty());
        when(brandService.findIdByName("Zalman")).thenReturn(Optional.empty());
        when(brandService.create("Zalman", "https://openshop.uz/brands/zalman.png")).thenReturn(BRAND_ID);
        when(productService.create(SITE_ID, BRAND_ID, message.product(), SCRAPED_AT)).thenReturn(PRODUCT_ID);

        service.ingest(message);

        verify(brandService).create("Zalman", "https://openshop.uz/brands/zalman.png");
        verify(productService).create(SITE_ID, BRAND_ID, message.product(), SCRAPED_AT);
    }

    @Test
    void existingBrand_isReusedWithoutCreating() {
        CrawlerProductMessage message = fullMessage();
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.of(SITE_ID));
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.empty());
        when(productService.create(SITE_ID, BRAND_ID, message.product(), SCRAPED_AT)).thenReturn(PRODUCT_ID);

        service.ingest(message);

        verify(brandService, never()).create(any(), any());
        verify(productService).create(SITE_ID, BRAND_ID, message.product(), SCRAPED_AT);
    }

    @Test
    void existingProduct_doesNotTouchBrand() {
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.of(SITE_ID));
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.of(PRODUCT_ID));

        service.ingest(fullMessage());

        verify(brandService, never()).findIdByName(any());
        verify(brandService, never()).create(any(), any());
    }

    @Test
    void noBrandInMessage_createsProductWithoutBrand() {
        String productWithoutBrand = """
                "product":{"externalId":"111799","name":"Zalman Z10 DS","brand":"  "}""";
        CrawlerProductMessage message = message("\"schemaVersion\":1", "\"scrapedAt\":\"2026-11-26T22:00:00Z\"",
                SITE_JSON, productWithoutBrand, PRICE_JSON);
        when(siteService.findIdByCode("openshop")).thenReturn(Optional.of(SITE_ID));
        when(productService.findIdBySiteIdAndExternalId(SITE_ID, "111799")).thenReturn(Optional.empty());
        when(productService.create(SITE_ID, null, message.product(), SCRAPED_AT)).thenReturn(PRODUCT_ID);

        service.ingest(message);

        verify(brandService, never()).create(any(), any());
        verify(productService).create(SITE_ID, null, message.product(), SCRAPED_AT);
    }
}
