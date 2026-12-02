package main.example.hisba_main.product.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.dto.ProductSearchRequest;
import main.example.hisba_main.product.dto.ProductSearchResult;
import main.example.hisba_main.product.service.ProductSearchService;
import main.example.hisba_main.product.service.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Products", description = "Product offers scraped by hisba-crawler")
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final ProductSearchService productSearchService;

    @Operation(summary = "Get one product by id")
    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable UUID id) {
        return productService.getById(id);
    }

    @Operation(summary = "Find a product of one site by its page URL (QR code) or external id")
    @GetMapping("/lookup")
    public ProductResponse lookup(@RequestParam String siteCode,
                                  @RequestParam(required = false) String url,
                                  @RequestParam(required = false) String externalId) {
        return productService.lookup(siteCode, url, externalId);
    }

    @Operation(summary = "Search products by brand, model and name; best matches first, with a 0..1 score")
    @PostMapping("/search")
    public List<ProductSearchResult> search(@RequestBody ProductSearchRequest request) {
        return productSearchService.search(request);
    }
}
