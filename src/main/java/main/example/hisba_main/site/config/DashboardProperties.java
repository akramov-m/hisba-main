package main.example.hisba_main.site.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("hisba.dashboard")
public record DashboardProperties(
        String zone,
        int defaultPeriodDays,
        int maxPeriodDays
) {
}
