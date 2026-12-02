package main.example.hisba_main.site.service;

import main.example.hisba_main.site.dto.SiteDashboardResponse;
import main.example.hisba_main.site.dto.SitesOverviewResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface SiteDashboardService {

    SiteDashboardResponse getDashboard(UUID siteId, LocalDate from, LocalDate to);

    SitesOverviewResponse getOverview();
}
