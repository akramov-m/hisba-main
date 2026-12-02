package main.example.hisba_main.brand.dto;

import java.util.UUID;

public record BrandResponse(
        UUID id,
        String name,
        String imageUrl
) {
}
