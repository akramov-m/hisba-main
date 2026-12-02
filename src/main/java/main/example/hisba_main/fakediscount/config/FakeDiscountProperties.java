package main.example.hisba_main.fakediscount.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;

@ConfigurationProperties("hisba.fake-discount")
public record FakeDiscountProperties(
        int windowDays,
        int minObservations,
        BigDecimal minRaisePercent,
        BigDecimal returnTolerancePercent,
        BigDecimal oldPriceTolerancePercent,
        boolean backfillOnStartup,
        Scan scan
) {

    public record Scan(
            boolean enabled,
            String cron,
            ZoneId zone,
            LocalTime crawlerStart,
            Duration quietPeriod
    ) {
    }
}
