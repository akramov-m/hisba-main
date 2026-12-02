package main.example.hisba_main.fakediscount.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.fakediscount.service.FakeDiscountService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(FakeDiscountProperties.class)
public class FakeDiscountBackfillRunner implements ApplicationRunner {

    private final FakeDiscountProperties properties;
    private final FakeDiscountService fakeDiscountService;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.backfillOnStartup()) {
            log.info("Fake discount backfill disabled (FAKE_DISCOUNT_BACKFILL_ON_STARTUP=false)");
            return;
        }
        long started = System.nanoTime();
        try {
            int saved = fakeDiscountService.scanAll();
            log.info("Fake discount backfill finished: saved={}, took={} ms", saved,
                    (System.nanoTime() - started) / 1_000_000);
        } catch (RuntimeException e) {
            log.error("Fake discount backfill failed; the application keeps running", e);
        }
    }
}
