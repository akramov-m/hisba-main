package main.example.hisba_main.product.dto;

import java.util.UUID;

public record ProductResponse(
        UUID id,
        String siteCode,
        String siteName,
        String name,
        String brand,
        String model,
        String category,
        String url,
        String imageUrl
) {
}
