package main.example.hisba_main.fakediscount.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.ConflictException;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.fakediscount.dto.FakeDiscountCreateRequest;
import main.example.hisba_main.fakediscount.dto.FakeDiscountFilter;
import main.example.hisba_main.fakediscount.dto.FakeDiscountPageResponse;
import main.example.hisba_main.fakediscount.dto.FakeDiscountResponse;
import main.example.hisba_main.fakediscount.dto.WarningPromotionMessage;
import main.example.hisba_main.fakediscount.dto.WarningSentResponse;
import main.example.hisba_main.fakediscount.entity.FakeDiscount;
import main.example.hisba_main.fakediscount.entity.FakeDiscountStatus;
import main.example.hisba_main.fakediscount.entity.FakeDiscountType;
import main.example.hisba_main.fakediscount.mapper.FakeDiscountMapper;
import main.example.hisba_main.fakediscount.producer.WarningPromotionProducer;
import main.example.hisba_main.fakediscount.repository.FakeDiscountRepository;
import main.example.hisba_main.fakediscount.service.FakeDiscountService;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import main.example.hisba_main.productpricehistory.service.PromotionService;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.service.SiteService;
import main.example.hisba_main.user.dto.UserResponse;
import main.example.hisba_main.user.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FakeDiscountServiceImpl implements FakeDiscountService {

    static final int MAX_PAGE_SIZE = 100;

    private final FakeDiscountRepository fakeDiscountRepository;
    private final FakeDiscountMapper fakeDiscountMapper;
    private final FakeDiscountDetector fakeDiscountDetector;
    private final ProductPriceHistoryService productPriceHistoryService;
    private final ProductService productService;
    private final SiteService siteService;
    private final UserService userService;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;
    private final PromotionService promotionService;
    private final WarningPromotionProducer warningPromotionProducer;

    @Override
    @Transactional
    public boolean checkLatestPromotion(UUID siteId, UUID productId) {
        return fakeDiscountDetector.detectLatest(productPriceHistoryService.findObservations(productId))
                .map(finding -> record(siteId, productId, finding))
                .orElse(false);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int scanAll() {
        List<ProductFindings> found = new ArrayList<>();
        productPriceHistoryService.forEachProductObservations(product -> {
            List<FakeDiscountCreateRequest> findings = fakeDiscountDetector.detectAll(product.observations());
            if (!findings.isEmpty()) {
                found.add(new ProductFindings(product.siteId(), product.productId(), findings));
            }
        });
        int created = 0;
        for (ProductFindings product : found) {
            Integer count = transactionTemplate.execute(status -> {
                int productCreated = 0;
                for (FakeDiscountCreateRequest finding : product.findings()) {
                    if (record(product.siteId(), product.productId(), finding)) {
                        productCreated++;
                    }
                }
                return productCreated;
            });
            created += count == null ? 0 : count;
        }
        return created;
    }

    @Override
    @Transactional
    public boolean record(UUID siteId, UUID productId, FakeDiscountCreateRequest request) {
        Optional<Instant> lastRecorded = fakeDiscountRepository.findLastPromotionStartedAt(productId);
        if (lastRecorded.isPresent() && !request.promotionStartedAt().isAfter(lastRecorded.get())) {
            log.debug("Promotion already recorded: productId={}, promotionId={}", productId, request.promotionId());
            return false;
        }

        Instant now = clock.instant();
        ProductPriceHistory promotion = productPriceHistoryService.getReference(request.promotionId());
        Optional<FakeDiscount> open = fakeDiscountRepository.findByProductIdAndStatus(productId, FakeDiscountStatus.NEW);
        FakeDiscount fakeDiscount;
        if (open.isPresent()) {
            fakeDiscount = open.get();
            fakeDiscountMapper.applyDetection(fakeDiscount, request, promotion, now);
            fakeDiscount.setDetectionsCount(fakeDiscount.getDetectionsCount() + 1);
        } else {
            fakeDiscount = fakeDiscountMapper.toEntity(request, productService.getReference(productId),
                    siteService.getReference(siteId), promotion, now);
        }

        try {
            FakeDiscount saved = fakeDiscountRepository.saveAndFlush(fakeDiscount);
            log.info("Fake discount {}: id={}, productId={}, siteId={}, promotionId={}, priceRaised={}, "
                            + "inflatedOldPrice={}, amount={} {}, detections={}",
                    open.isPresent() ? "detected again" : "detected", saved.getId(), productId, siteId,
                    request.promotionId(), request.priceRaisedBeforeDiscount(), request.inflatedOldPrice(),
                    request.promotionAmount(), request.currency(), saved.getDetectionsCount());
            return open.isEmpty();
        } catch (RuntimeException e) {
            log.error("Failed to save fake discount: productId={}, siteId={}, promotionId={}",
                    productId, siteId, request.promotionId(), e);
            throw e;
        }
    }

    @Override
    public FakeDiscountPageResponse findAll(FakeDiscountFilter filter) {
        if (filter.page() < 0) {
            throw new BadRequestException("page must not be negative");
        }
        if (filter.size() < 1 || filter.size() > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Page<FakeDiscount> page = fakeDiscountRepository.search(filter.status(), filter.siteId(),
                filter.type() == FakeDiscountType.PRICE_RAISED_BEFORE_DISCOUNT,
                filter.type() == FakeDiscountType.INFLATED_OLD_PRICE,
                PageRequest.of(filter.page(), filter.size()));
        return new FakeDiscountPageResponse(toResponses(page.getContent()), filter.page(), filter.size(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    public FakeDiscountResponse getById(UUID fakeDiscountId) {
        return toResponses(List.of(find(fakeDiscountId))).getFirst();
    }

    @Override
    @Transactional
    public FakeDiscountResponse markReviewed(UUID fakeDiscountId, UUID reviewerId, String note) {
        FakeDiscount fakeDiscount = find(fakeDiscountId);
        if (fakeDiscount.getStatus() == FakeDiscountStatus.REVIEWED) {
            throw new ConflictException("Fake discount already reviewed: " + fakeDiscountId);
        }
        fakeDiscount.setStatus(FakeDiscountStatus.REVIEWED);
        fakeDiscount.setReviewedAt(clock.instant());
        fakeDiscount.setReviewedBy(userService.getReference(reviewerId));
        fakeDiscount.setReviewNote(note == null || note.isBlank() ? null : note.trim());

        try {
            FakeDiscount saved = fakeDiscountRepository.saveAndFlush(fakeDiscount);
            log.info("Fake discount reviewed: id={}, reviewerId={}", saved.getId(), reviewerId);
            return toResponses(List.of(saved)).getFirst();
        } catch (RuntimeException e) {
            log.error("Failed to mark fake discount reviewed: id={}, reviewerId={}", fakeDiscountId, reviewerId, e);
            throw e;
        }
    }

    @Override
    public WarningSentResponse sendWarning(UUID fakeDiscountId, UUID senderId) {
        FakeDiscountResponse fakeDiscount = getById(fakeDiscountId);
        WarningPromotionMessage message = new WarningPromotionMessage(
                WarningPromotionMessage.SCHEMA_VERSION,
                UUID.randomUUID(),
                clock.instant(),
                userService.getById(senderId),
                fakeDiscount,
                promotionService.getById(fakeDiscount.evidence().promotionId()));
        String topic = warningPromotionProducer.send(message);
        log.info("Warning sent for fake discount: id={}, senderId={}, messageId={}", fakeDiscountId, senderId,
                message.messageId());
        return new WarningSentResponse(message.messageId(), fakeDiscountId, topic, message.sentAt());
    }

    private FakeDiscount find(UUID fakeDiscountId) {
        return fakeDiscountRepository.findById(fakeDiscountId)
                .orElseThrow(() -> new NotFoundException("Fake discount not found: " + fakeDiscountId));
    }

    private List<FakeDiscountResponse> toResponses(List<FakeDiscount> fakeDiscounts) {
        Map<UUID, ProductResponse> products = productService
                .findResponsesByIds(fakeDiscounts.stream().map(f -> f.getProduct().getId()).distinct().toList())
                .stream()
                .collect(Collectors.toMap(ProductResponse::id, Function.identity()));
        Map<UUID, SiteResponse> sites = siteService.findAll().stream()
                .collect(Collectors.toMap(SiteResponse::id, Function.identity()));
        Map<UUID, UserResponse> reviewers = fakeDiscounts.stream()
                .map(FakeDiscount::getReviewedBy)
                .filter(Objects::nonNull)
                .map(user -> user.getId())
                .distinct()
                .collect(Collectors.toMap(Function.identity(), userService::getById));
        return fakeDiscounts.stream()
                .map(f -> fakeDiscountMapper.toResponse(f, products.get(f.getProduct().getId()),
                        sites.get(f.getSite().getId()),
                        f.getReviewedBy() == null ? null : reviewers.get(f.getReviewedBy().getId())))
                .toList();
    }

    private record ProductFindings(UUID siteId, UUID productId, List<FakeDiscountCreateRequest> findings) {
    }
}
