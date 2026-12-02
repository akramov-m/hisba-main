package main.example.hisba_main.site.service;

import main.example.hisba_main.productpricehistory.dto.PromotionFilter;
import main.example.hisba_main.productpricehistory.dto.PromotionPageResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionStatus;
import main.example.hisba_main.site.dto.SiteBrandStatsResponse;
import main.example.hisba_main.site.dto.SiteDashboardResponse;
import main.example.hisba_main.site.dto.SitesOverviewResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface SiteDashboardService {

    SiteDashboardResponse getDashboard(UUID siteId, LocalDate from, LocalDate to);

    SitesOverviewResponse getOverview();

    PromotionPageResponse getPromotions(UUID siteId, LocalDate from, LocalDate to, PromotionStatus status,
                                        PromotionFilter filter);

    SiteBrandStatsResponse getBrandStats(UUID siteId, LocalDate from, LocalDate to);
}
