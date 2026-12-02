package main.example.hisba_main.fakediscount.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.fakediscount.config.FakeDiscountProperties;
import main.example.hisba_main.fakediscount.service.FakeDiscountService;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "hisba.fake-discount.scan.enabled", havingValue = "true", matchIfMissing = true)
public class FakeDiscountScanJob {

    private final FakeDiscountService fakeDiscountService;
    private final ProductPriceHistoryService productPriceHistoryService;
    private final FakeDiscountProperties properties;
    private final Clock clock;
    private final AtomicReference<LocalDate> lastScanDate = new AtomicReference<>();

    @Scheduled(cron = "${hisba.fake-discount.scan.cron}", zone = "${hisba.fake-discount.scan.zone}")
    public void scanAfterCrawl() {
        FakeDiscountProperties.Scan scan = properties.scan();
        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, scan.zone());
        if (today.equals(lastScanDate.get())) {
            return;
        }

        Instant crawlStart = today.atTime(scan.crawlerStart()).atZone(scan.zone()).toInstant();
        Optional<Instant> lastReceived = productPriceHistoryService.findLastReceivedAt();
        if (lastReceived.isEmpty() || lastReceived.get().isBefore(crawlStart)) {
            log.info("Fake discount scan waits: no price data received since today's crawl start {}", crawlStart);
            return;
        }
        if (lastReceived.get().isAfter(now.minus(scan.quietPeriod()))) {
            log.info("Fake discount scan waits: crawler still sending (last price received at {})", lastReceived.get());
            return;
        }

        long started = System.nanoTime();
        int saved = fakeDiscountService.scanAll();
        lastScanDate.set(today);
        log.info("Daily fake discount scan finished: date={}, saved={}, took={} ms", today, saved,
                (System.nanoTime() - started) / 1_000_000);
    }
}
