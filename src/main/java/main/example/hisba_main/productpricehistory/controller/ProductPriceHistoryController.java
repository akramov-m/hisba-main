package main.example.hisba_main.productpricehistory.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryResponse;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@Tag(name = "Product price history", description = "Every price observation of a product")
@RestController
@RequestMapping("/api/product-price-history")
@RequiredArgsConstructor
public class ProductPriceHistoryController {

    private final ProductPriceHistoryService productPriceHistoryService;

    @Operation(summary = "All price observations of one product in [from, to], oldest first")
    @GetMapping("/{productId}")
    public ProductPriceHistoryResponse getHistory(
            @PathVariable UUID productId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return productPriceHistoryService.getHistory(productId, from, to);
    }
}
