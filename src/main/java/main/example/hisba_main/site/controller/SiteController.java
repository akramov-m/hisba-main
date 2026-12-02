package main.example.hisba_main.site.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import main.example.hisba_main.brand.dto.BrandResponse;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.site.dto.SiteDashboardResponse;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.dto.SitesOverviewResponse;
import main.example.hisba_main.site.service.SiteDashboardService;
import main.example.hisba_main.site.service.SiteService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Tag(name = "Sites", description = "Marketplaces scraped by hisba-crawler")
@RestController
@RequestMapping("/api/sites")
@RequiredArgsConstructor
public class SiteController {

    private final SiteService siteService;
    private final SiteDashboardService siteDashboardService;
    private final ProductService productService;

    @Operation(summary = "List all marketplaces (id, name, logo) for the sidebar")
    @GetMapping
    public List<SiteResponse> findAll() {
        return siteService.findAll();
    }

    @Operation(summary = "Overview of all marketplaces: products, sites, brands, price changes in the last 24 hours")
    @GetMapping("/overview")
    public SitesOverviewResponse getOverview() {
        return siteDashboardService.getOverview();
    }

    @Operation(summary = "List brands (id, name, image) that have products on one marketplace")
    @GetMapping("/{siteId}/brands")
    public List<BrandResponse> findBrands(@PathVariable UUID siteId) {
        return productService.findBrandsBySiteId(siteId);
    }

    @Operation(summary = "Site dashboard: summary cards and daily promotion chart in one response")
    @GetMapping("/{siteId}/dashboard")
    public SiteDashboardResponse getDashboard(
            @PathVariable UUID siteId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return siteDashboardService.getDashboard(siteId, from, to);
    }
}
