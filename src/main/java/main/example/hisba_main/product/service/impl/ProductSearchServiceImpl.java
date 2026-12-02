package main.example.hisba_main.product.service.impl;

import lombok.RequiredArgsConstructor;
import main.example.hisba_main.brand.service.BrandService;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.dto.ProductSearchRequest;
import main.example.hisba_main.product.dto.ProductSearchResult;
import main.example.hisba_main.product.mapper.ProductMapper;
import main.example.hisba_main.product.repository.ProductRepository;
import main.example.hisba_main.product.repository.ProductSearchCandidateView;
import main.example.hisba_main.product.service.ProductSearchService;
import main.example.hisba_main.site.service.SiteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductSearchServiceImpl implements ProductSearchService {

    static final int DEFAULT_LIMIT = 5;
    static final int MAX_LIMIT = 50;
    static final int CANDIDATE_LIMIT = 100;
    static final int MIN_PARTIAL_MODEL_LENGTH = 4;
    static final double MIN_NAME_SIMILARITY = 0.3;

    static final int MODEL_EXACT = 3;
    static final int MODEL_IN_NAME = 2;
    static final int MODEL_PARTIAL = 1;

    static final double EXACT_SCORE = 0.90;
    static final double IN_NAME_SCORE = 0.85;
    static final double PARTIAL_SCORE = 0.70;
    static final double NAME_WEIGHT = 0.60;
    static final double NAME_TIE_BREAK = 0.02;

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final SiteService siteService;
    private final BrandService brandService;

    @Override
    public List<ProductSearchResult> search(ProductSearchRequest request) {
        int limit = resolveLimit(request.limit());
        String model = productMapper.normalizeModel(request.model());
        String name = isBlank(request.name()) ? "" : request.name().trim();
        if (model.isEmpty() && name.isEmpty()) {
            return List.of();
        }

        UUID siteId = null;
        if (!isBlank(request.siteCode())) {
            Optional<UUID> site = siteService.findIdByCode(request.siteCode());
            if (site.isEmpty()) {
                return List.of();
            }
            siteId = site.get();
        }

        boolean brandRequested = !isBlank(request.brand());
        UUID brandId = brandRequested ? brandService.findIdByName(request.brand()).orElse(null) : null;

        return productRepository.findSearchCandidates(siteId, model, name, MIN_PARTIAL_MODEL_LENGTH,
                        MIN_NAME_SIMILARITY, CANDIDATE_LIMIT).stream()
                .map(candidate -> toResult(candidate, brandMatch(brandRequested, brandId, candidate.getBrandId())))
                .filter(result -> result.score() > 0)
                .sorted(Comparator.comparingDouble(ProductSearchResult::score).reversed())
                .limit(limit)
                .toList();
    }

    static int resolveLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_LIMIT;
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new BadRequestException("limit must be between 1 and " + MAX_LIMIT);
        }
        return limit;
    }

    static BrandMatch brandMatch(boolean brandRequested, UUID requestedBrandId, UUID productBrandId) {
        if (!brandRequested || productBrandId == null) {
            return BrandMatch.UNKNOWN;
        }
        return productBrandId.equals(requestedBrandId) ? BrandMatch.SAME : BrandMatch.DIFFERENT;
    }

    static double score(int modelMatch, BrandMatch brand, double nameSimilarity) {
        double nameScore = clamp(NAME_WEIGHT * nameSimilarity + Math.min(brand.adjustment, 0), 0, NAME_WEIGHT);
        double modelScore = modelMatch == 0
                ? 0
                : modelBase(modelMatch) + brand.adjustment + NAME_TIE_BREAK * nameSimilarity;
        return Math.round(clamp(Math.max(modelScore, nameScore), 0, 1) * 100) / 100.0;
    }

    private static double modelBase(int modelMatch) {
        return switch (modelMatch) {
            case MODEL_EXACT -> EXACT_SCORE;
            case MODEL_IN_NAME -> IN_NAME_SCORE;
            case MODEL_PARTIAL -> PARTIAL_SCORE;
            default -> 0;
        };
    }

    private static ProductSearchResult toResult(ProductSearchCandidateView candidate, BrandMatch brand) {
        ProductResponse product = new ProductResponse(candidate.getId(), candidate.getSiteCode(),
                candidate.getSiteName(), candidate.getName(), candidate.getBrand(), candidate.getModel(),
                candidate.getCategory(), candidate.getUrl(), candidate.getImageUrl());
        double similarity = candidate.getNameSimilarity() != null ? candidate.getNameSimilarity() : 0;
        return new ProductSearchResult(product, score(candidate.getModelMatch(), brand, similarity));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    enum BrandMatch {
        SAME(0.08),
        UNKNOWN(0),
        DIFFERENT(-0.30);

        private final double adjustment;

        BrandMatch(double adjustment) {
            this.adjustment = adjustment;
        }
    }
}
