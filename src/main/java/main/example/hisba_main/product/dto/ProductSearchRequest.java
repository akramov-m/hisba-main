package main.example.hisba_main.product.dto;

public record ProductSearchRequest(
        String siteCode,
        String brand,
        String model,
        String name,
        Integer limit
) {
}
