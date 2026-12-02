package main.example.hisba_main.checkresult.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CheckResultResponse(
        UUID id,
        Instant createdAt,
        String source,
        String verdict,
        String siteCode,
        UUID productId,
        String currency,
        Map<String, Object> claim,
        Map<String, Object> analysis,
        List<Map<String, Object>> rules,
        Map<String, Object> extraction,
        boolean needsReview,
        String imageSha256,
        Instant checkedAt
) {
}
