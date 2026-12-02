package main.example.hisba_main.site.service.impl;

import lombok.RequiredArgsConstructor;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.site.config.DashboardProperties;
import main.example.hisba_main.site.dto.DashboardPeriod;
import main.example.hisba_main.site.service.DashboardPeriodResolver;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class DashboardPeriodResolverImpl implements DashboardPeriodResolver {

    private final DashboardProperties properties;
    private final Clock clock;

    @Override
    public DashboardPeriod resolve(LocalDate from, LocalDate to) {
        ZoneId zone = ZoneId.of(properties.zone());
        LocalDate end = to != null ? to : LocalDate.now(clock.withZone(zone));
        LocalDate start = from != null ? from : end.minusDays(properties.defaultPeriodDays() - 1L);

        if (start.isAfter(end)) {
            throw new BadRequestException("'from' (" + start + ") must not be after 'to' (" + end + ")");
        }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > properties.maxPeriodDays()) {
            throw new BadRequestException("Period is " + days + " days; maximum is " + properties.maxPeriodDays());
        }
        return new DashboardPeriod(start, end, zone);
    }
}
