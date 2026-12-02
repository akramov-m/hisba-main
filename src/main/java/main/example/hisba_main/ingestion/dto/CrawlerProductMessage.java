package main.example.hisba_main.ingestion.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import main.example.hisba_main.product.dto.ProductCreateRequest;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryCreateRequest;
import main.example.hisba_main.site.dto.SiteCreateRequest;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CrawlerProductMessage(
        Integer schemaVersion,
        Instant scrapedAt,
        SiteCreateRequest site,
        ProductCreateRequest product,
        ProductPriceHistoryCreateRequest price
) {
}
