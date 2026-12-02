package main.example.hisba_main.site.dto;

import java.util.UUID;

public record SiteResponse(
        UUID id,
        String name,
        String logoUrl
) {
}
