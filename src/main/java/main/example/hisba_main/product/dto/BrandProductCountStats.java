package main.example.hisba_main.product.dto;

import main.example.hisba_main.brand.dto.BrandResponse;

public record BrandProductCountStats(
        BrandResponse brand,
        long total,
        long added
) {
}
