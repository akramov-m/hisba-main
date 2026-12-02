package main.example.hisba_main.checkresult.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CheckResultCreateRequest(
        String source,
        String verdict,
        String siteCode,
        UUID productId,
        String currency,
        Map<String, Object> claim,
        Map<String, Object> analysis,
        List<Map<String, Object>> rules,
        Map<String, Object> extraction,
        Boolean needsReview,
        String imageSha256,
        Instant checkedAt
) {
}
