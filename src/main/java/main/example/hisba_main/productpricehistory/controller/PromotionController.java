package main.example.hisba_main.productpricehistory.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import main.example.hisba_main.productpricehistory.dto.PromotionDetailsResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionFilter;
import main.example.hisba_main.productpricehistory.dto.PromotionPageResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionSort;
import main.example.hisba_main.productpricehistory.service.PromotionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.UUID;

@Tag(name = "Promotions", description = "Products on sale now, derived from price history")
@RestController
@RequestMapping("/api/promotions")
@RequiredArgsConstructor
public class PromotionController {

    private final PromotionService promotionService;

    @Operation(summary = "Active promotions: products whose latest price observation is on sale, paged")
    @GetMapping
    public PromotionPageResponse findActive(
            @RequestParam(required = false) UUID siteId,
            @RequestParam(required = false) UUID brandId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BigDecimal minDiscount,
            @RequestParam(defaultValue = "DISCOUNT") PromotionSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return promotionService.findActive(new PromotionFilter(siteId, brandId, q, minDiscount, sort, page, size));
    }

    @Operation(summary = "Everything about one promotion: product, prices during and before it, price history")
    @GetMapping("/{promotionId}")
    public PromotionDetailsResponse getById(@PathVariable UUID promotionId) {
        return promotionService.getById(promotionId);
    }
}
