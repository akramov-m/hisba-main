package main.example.hisba_main.site.service.impl;

import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.site.config.DashboardProperties;
import main.example.hisba_main.site.dto.DashboardPeriod;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DashboardPeriodResolverImplTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-27T20:30:00Z"), ZoneOffset.UTC);
    private final DashboardPeriodResolverImpl resolver =
            new DashboardPeriodResolverImpl(new DashboardProperties("Asia/Tashkent", 30, 366), clock);

    @Test
    void defaultsToLast30DaysEndingTodayInConfiguredZone() {
        DashboardPeriod period = resolver.resolve(null, null);

        assertThat(period.to()).isEqualTo(LocalDate.parse("2026-11-28"));
        assertThat(period.from()).isEqualTo(LocalDate.parse("2026-10-30"));
        assertThat(period.dates()).hasSize(30);
    }

    @Test
    void periodBoundsAreLocalMidnights() {
        DashboardPeriod period = resolver.resolve(LocalDate.parse("2026-11-01"), LocalDate.parse("2026-11-28"));

        assertThat(period.start()).isEqualTo(Instant.parse("2026-10-31T19:00:00Z"));
        assertThat(period.end()).isEqualTo(Instant.parse("2026-11-28T19:00:00Z"));
    }

    @Test
    void onlyToGiven_fromIsDefaultLengthBefore() {
        DashboardPeriod period = resolver.resolve(null, LocalDate.parse("2026-11-10"));

        assertThat(period.from()).isEqualTo(LocalDate.parse("2026-10-12"));
    }

    @Test
    void fromAfterTo_isRejected() {
        assertThatThrownBy(() -> resolver.resolve(LocalDate.parse("2026-11-10"), LocalDate.parse("2026-11-01")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void tooLongPeriod_isRejected() {
        assertThatThrownBy(() -> resolver.resolve(LocalDate.parse("2025-01-01"), LocalDate.parse("2026-11-28")))
                .isInstanceOf(BadRequestException.class);
    }
}
