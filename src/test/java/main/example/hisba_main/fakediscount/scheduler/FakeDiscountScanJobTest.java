package main.example.hisba_main.fakediscount.scheduler;

import main.example.hisba_main.fakediscount.config.FakeDiscountProperties;
import main.example.hisba_main.fakediscount.service.FakeDiscountService;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FakeDiscountScanJobTest {

    private static final Instant NOW = Instant.parse("2026-12-03T01:00:00Z");
    private static final Instant CRAWL_START = Instant.parse("2026-12-02T22:00:00Z");

    private FakeDiscountService fakeDiscountService;
    private ProductPriceHistoryService productPriceHistoryService;
    private FakeDiscountScanJob job;

    @BeforeEach
    void setUp() {
        fakeDiscountService = mock(FakeDiscountService.class);
        productPriceHistoryService = mock(ProductPriceHistoryService.class);
        FakeDiscountProperties properties = new FakeDiscountProperties(30, 7, BigDecimal.ONE, BigDecimal.ONE,
                BigDecimal.ONE, false, new FakeDiscountProperties.Scan(true, "0 */15 4-11 * * *",
                ZoneId.of("Asia/Tashkent"), LocalTime.of(3, 0), Duration.ofMinutes(30)));
        job = new FakeDiscountScanJob(fakeDiscountService, productPriceHistoryService, properties,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void crawlFinishedAndQuiet_scansOncePerDay() {
        when(productPriceHistoryService.findLastReceivedAt()).thenReturn(Optional.of(NOW.minusSeconds(45 * 60)));

        job.scanAfterCrawl();
        job.scanAfterCrawl();

        verify(fakeDiscountService, times(1)).scanAll();
    }

    @Test
    void crawlerStillSending_waits() {
        when(productPriceHistoryService.findLastReceivedAt()).thenReturn(Optional.of(NOW.minusSeconds(5 * 60)));

        job.scanAfterCrawl();

        verify(fakeDiscountService, never()).scanAll();
    }

    @Test
    void nothingReceivedSinceTodaysCrawlStart_waits() {
        when(productPriceHistoryService.findLastReceivedAt()).thenReturn(Optional.of(CRAWL_START.minusSeconds(60)));
        job.scanAfterCrawl();
        when(productPriceHistoryService.findLastReceivedAt()).thenReturn(Optional.empty());
        job.scanAfterCrawl();

        verify(fakeDiscountService, never()).scanAll();
    }
}
