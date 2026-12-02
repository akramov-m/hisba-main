package main.example.hisba_main.checkresult.mapper;

import main.example.hisba_main.checkresult.dto.CheckResultCreateRequest;
import main.example.hisba_main.checkresult.dto.CheckResultResponse;
import main.example.hisba_main.checkresult.entity.CheckResult;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class CheckResultMapper {

    public CheckResult toEntity(CheckResultCreateRequest dto) {
        CheckResult result = new CheckResult();
        result.setSource(dto.source().trim().toLowerCase(Locale.ROOT));
        result.setVerdict(dto.verdict().trim().toLowerCase(Locale.ROOT));
        result.setSiteCode(blankToNull(dto.siteCode()));
        result.setProductId(dto.productId());
        result.setCurrency(dto.currency() == null || dto.currency().isBlank()
                ? null : dto.currency().trim().toUpperCase(Locale.ROOT));
        result.setClaim(dto.claim());
        result.setAnalysis(dto.analysis());
        result.setRules(dto.rules());
        result.setExtraction(dto.extraction());
        result.setNeedsReview(Boolean.TRUE.equals(dto.needsReview()));
        result.setImageSha256(dto.imageSha256() == null || dto.imageSha256().isBlank()
                ? null : dto.imageSha256().trim().toLowerCase(Locale.ROOT));
        result.setCheckedAt(dto.checkedAt());
        return result;
    }

    public CheckResultResponse toResponse(CheckResult result) {
        return new CheckResultResponse(
                result.getId(),
                result.getCreatedAt(),
                result.getSource(),
                result.getVerdict(),
                result.getSiteCode(),
                result.getProductId(),
                result.getCurrency(),
                result.getClaim(),
                result.getAnalysis(),
                result.getRules(),
                result.getExtraction(),
                result.isNeedsReview(),
                result.getImageSha256(),
                result.getCheckedAt());
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
