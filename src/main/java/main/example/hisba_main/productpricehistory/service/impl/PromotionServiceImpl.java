package main.example.hisba_main.productpricehistory.service.impl;

import lombok.RequiredArgsConstructor;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.productpricehistory.dto.PriceObservation;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryItem;
import main.example.hisba_main.productpricehistory.dto.PromotionDetailsResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionDetailsResponse.DuringPromotion;
import main.example.hisba_main.productpricehistory.dto.PromotionDetailsResponse.PriceWindow;
import main.example.hisba_main.productpricehistory.dto.PromotionFilter;
import main.example.hisba_main.productpricehistory.dto.PromotionPageResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionPrice;
import main.example.hisba_main.productpricehistory.dto.PromotionResponse;
import main.example.hisba_main.productpricehistory.dto.PromotionSort;
import main.example.hisba_main.productpricehistory.dto.PromotionStatus;
import main.example.hisba_main.productpricehistory.entity.Availability;
import main.example.hisba_main.productpricehistory.repository.PeriodPromotionView;
import main.example.hisba_main.productpricehistory.repository.PriceRowOwnerView;
import main.example.hisba_main.productpricehistory.repository.ProductPriceHistoryRepository;
import main.example.hisba_main.productpricehistory.repository.PromotionView;
import main.example.hisba_main.productpricehistory.service.PromotionService;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.service.SiteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PromotionServiceImpl implements PromotionService {

    static final int MAX_PAGE_SIZE = 100;
    static final Duration SHORT_WINDOW = Duration.ofDays(30);
    static final Duration LONG_WINDOW = Duration.ofDays(120);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ProductPriceHistoryRepository productPriceHistoryRepository;
    private final ProductService productService;
    private final SiteService siteService;
    private final Clock clock;

    @Override
    public PromotionPageResponse findActive(PromotionFilter filter) {
        Query query = query(filter);
        Instant now = clock.instant();

        long total = productPriceHistoryRepository.countActivePromotions(now, filter.siteId(), filter.brandId(),
                query.q(), query.minDiscount());
        List<PromotionView> views = total == 0 ? List.of()
                : productPriceHistoryRepository.findActivePromotions(now, filter.siteId(), filter.brandId(),
                query.q(), query.minDiscount(), query.sort().name(), filter.size(), query.offset());

        Map<UUID, ProductResponse> products = productsById(views);
        Map<UUID, SiteResponse> sites = sitesById();
        List<PromotionResponse> items = views.stream()
                .map(view -> toResponse(view, products, sites, PromotionStatus.ACTIVE, null))
                .toList();
        return page(items, filter, total);
    }

    @Override
    public PromotionPageResponse findBySite(UUID siteId, Instant from, Instant to, PromotionStatus status,
                                            PromotionFilter filter) {
        Query query = query(filter);
        String statusName = status == null ? "" : status.name();

        List<PeriodPromotionView> views = productPriceHistoryRepository.findSitePromotions(siteId, from, to,
                filter.brandId(), query.q(), query.minDiscount(), statusName, query.sort().name(), filter.size(),
                query.offset());
        long total = !views.isEmpty() ? views.getFirst().getTotal()
                : filter.page() == 0 ? 0
                : productPriceHistoryRepository.countSitePromotions(siteId, from, to, filter.brandId(), query.q(),
                query.minDiscount(), statusName);

        Map<UUID, ProductResponse> products = productsById(views);
        Map<UUID, SiteResponse> sites = sitesById();
        List<PromotionResponse> items = views.stream()
                .map(view -> toResponse(view, products, sites,
                        view.getEndedAt() == null ? PromotionStatus.ACTIVE : PromotionStatus.ENDED,
                        view.getEndedAt()))
                .toList();
        return page(items, filter, total);
    }

    private static Query query(PromotionFilter filter) {
        if (filter.page() < 0) {
            throw new BadRequestException("page must not be negative");
        }
        if (filter.size() < 1 || filter.size() > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        BigDecimal minDiscount = filter.minDiscount() == null ? BigDecimal.ZERO : filter.minDiscount();
        if (minDiscount.signum() < 0 || minDiscount.compareTo(HUNDRED) > 0) {
            throw new BadRequestException("minDiscount must be between 0 and 100");
        }
        return new Query(filter.q() == null ? "" : filter.q().trim(), minDiscount,
                filter.sort() == null ? PromotionSort.DISCOUNT : filter.sort(),
                (long) filter.page() * filter.size());
    }

    private Map<UUID, ProductResponse> productsById(List<? extends PromotionView> views) {
        return productService
                .findResponsesByIds(views.stream().map(PromotionView::getProductId).distinct().toList()).stream()
                .collect(Collectors.toMap(ProductResponse::id, Function.identity()));
    }

    private static PromotionResponse toResponse(PromotionView view, Map<UUID, ProductResponse> products,
                                                Map<UUID, SiteResponse> sites, PromotionStatus status,
                                                Instant endedAt) {
        return new PromotionResponse(view.getPromotionId(), products.get(view.getProductId()),
                sites.get(view.getSiteId()),
                new PromotionPrice(view.getLastSeenAt(), view.getAmount(), view.getOldAmount(),
                        view.getDiscountPercent(), view.getCurrency(), Availability.valueOf(view.getAvailability())),
                view.getStartedAt(), status, endedAt);
    }

    private static PromotionPageResponse page(List<PromotionResponse> items, PromotionFilter filter, long total) {
        int totalPages = (int) ((total + filter.size() - 1) / filter.size());
        return new PromotionPageResponse(items, filter.page(), filter.size(), total, totalPages);
    }

    @Override
    public PromotionDetailsResponse getById(UUID promotionId) {
        PriceRowOwnerView owner = productPriceHistoryRepository.findOwnerById(promotionId)
                .orElseThrow(() -> notFound(promotionId));
        List<PriceObservation> rows = productPriceHistoryRepository.findObservations(owner.getProductId());
        int index = indexOf(rows, promotionId);
        if (index < 0 || !rows.get(index).onSale()) {
            throw notFound(promotionId);
        }

        int start = index;
        while (start > 0 && rows.get(start - 1).onSale()) {
            start--;
        }
        int end = index;
        while (end + 1 < rows.size() && rows.get(end + 1).onSale()) {
            end++;
        }
        boolean ended = end + 1 < rows.size();
        PriceObservation first = rows.get(start);
        Instant startedAt = first.scrapedAt();
        Instant historyFrom = startedAt.minus(LONG_WINDOW);
        List<PriceObservation> before = rows.subList(0, start);

        return new PromotionDetailsResponse(
                first.id(),
                ended ? PromotionStatus.ENDED : PromotionStatus.ACTIVE,
                productService.getById(owner.getProductId()),
                sitesById().get(owner.getSiteId()),
                startedAt,
                ended ? rows.get(end + 1).scrapedAt() : null,
                toPrice(first),
                toPrice(rows.get(end)),
                duringPromotion(rows.subList(start, end + 1)),
                start > 0 ? toItem(rows.get(start - 1)) : null,
                priceWindow(before, startedAt.minus(SHORT_WINDOW), startedAt),
                priceWindow(before, historyFrom, startedAt),
                rows.stream()
                        .filter(row -> !row.scrapedAt().isBefore(historyFrom))
                        .map(PromotionServiceImpl::toItem)
                        .toList());
    }

    private static DuringPromotion duringPromotion(List<PriceObservation> rows) {
        List<BigDecimal> amounts = rows.stream().map(PriceObservation::amount).toList();
        List<BigDecimal> discounts = rows.stream().map(PriceObservation::effectiveDiscountPercent).toList();
        return new DuringPromotion(rows.size(),
                amounts.stream().min(Comparator.naturalOrder()).orElse(null),
                amounts.stream().max(Comparator.naturalOrder()).orElse(null),
                discounts.stream().min(Comparator.naturalOrder()).orElse(null),
                discounts.stream().max(Comparator.naturalOrder()).orElse(null));
    }

    private static PriceWindow priceWindow(List<PriceObservation> before, Instant from, Instant to) {
        List<PriceObservation> inWindow = before.stream()
                .filter(row -> !row.scrapedAt().isBefore(from))
                .toList();
        List<BigDecimal> inStock = inWindow.stream()
                .filter(PriceObservation::inStock)
                .map(PriceObservation::amount)
                .toList();
        BigDecimal average = inStock.isEmpty() ? null
                : inStock.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(inStock.size()), 2, RoundingMode.HALF_UP);
        return new PriceWindow(from, to, inWindow.size(), inStock.size(),
                inStock.stream().min(Comparator.naturalOrder()).orElse(null),
                inStock.stream().max(Comparator.naturalOrder()).orElse(null),
                average);
    }

    private static int indexOf(List<PriceObservation> rows, UUID id) {
        for (int i = 0; i < rows.size(); i++) {
            if (Objects.equals(rows.get(i).id(), id)) {
                return i;
            }
        }
        return -1;
    }

    private static PromotionPrice toPrice(PriceObservation row) {
        return new PromotionPrice(row.scrapedAt(), row.amount(), row.oldAmount(), row.effectiveDiscountPercent(),
                row.currency(), row.availability());
    }

    private static ProductPriceHistoryItem toItem(PriceObservation row) {
        return new ProductPriceHistoryItem(row.scrapedAt(), row.amount(), row.oldAmount(), row.discountPercent(),
                row.currency(), row.availability());
    }

    private Map<UUID, SiteResponse> sitesById() {
        return siteService.findAll().stream().collect(Collectors.toMap(SiteResponse::id, Function.identity()));
    }

    private record Query(String q, BigDecimal minDiscount, PromotionSort sort, long offset) {
    }

    private static NotFoundException notFound(UUID promotionId) {
        return new NotFoundException("Promotion not found: " + promotionId);
    }
}
