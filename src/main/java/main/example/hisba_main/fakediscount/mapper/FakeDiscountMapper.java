package main.example.hisba_main.fakediscount.mapper;

import main.example.hisba_main.fakediscount.dto.FakeDiscountCreateRequest;
import main.example.hisba_main.fakediscount.entity.FakeDiscount;
import main.example.hisba_main.fakediscount.dto.FakeDiscountResponse;
import main.example.hisba_main.fakediscount.entity.FakeDiscountStatus;
import main.example.hisba_main.fakediscount.entity.FakeDiscountType;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.entity.Product;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;
import main.example.hisba_main.site.dto.SiteResponse;
import main.example.hisba_main.site.entity.Site;
import main.example.hisba_main.user.dto.UserResponse;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
public class FakeDiscountMapper {

    public FakeDiscount toEntity(FakeDiscountCreateRequest request, Product product, Site site,
                                 ProductPriceHistory promotion, Instant detectedAt) {
        FakeDiscount fakeDiscount = new FakeDiscount();
        fakeDiscount.setProduct(product);
        fakeDiscount.setSite(site);
        fakeDiscount.setStatus(FakeDiscountStatus.NEW);
        fakeDiscount.setDetectionsCount(1);
        fakeDiscount.setFirstPromotionStartedAt(request.promotionStartedAt());
        fakeDiscount.setDetectedAt(detectedAt);
        applyDetection(fakeDiscount, request, promotion, detectedAt);
        return fakeDiscount;
    }

    public void applyDetection(FakeDiscount fakeDiscount, FakeDiscountCreateRequest request,
                               ProductPriceHistory promotion, Instant detectedAt) {
        fakeDiscount.setPriceRaisedBeforeDiscount(request.priceRaisedBeforeDiscount());
        fakeDiscount.setInflatedOldPrice(request.inflatedOldPrice());
        fakeDiscount.setPromotion(promotion);
        fakeDiscount.setPromotionStartedAt(request.promotionStartedAt());
        fakeDiscount.setPromotionAmount(request.promotionAmount());
        fakeDiscount.setClaimedOldAmount(request.claimedOldAmount());
        fakeDiscount.setClaimedDiscountPercent(request.claimedDiscountPercent());
        fakeDiscount.setRealDiscountPercent(request.realDiscountPercent());
        fakeDiscount.setLowestPriceBefore(request.lowestPriceBefore());
        fakeDiscount.setHighestPriceBefore(request.highestPriceBefore());
        fakeDiscount.setPriceBeforeRaise(request.priceBeforeRaise());
        fakeDiscount.setRaisedPrice(request.raisedPrice());
        fakeDiscount.setRaisePercent(request.raisePercent());
        fakeDiscount.setRaisedAt(request.raisedAt());
        fakeDiscount.setObservationsBefore(request.observationsBefore());
        fakeDiscount.setCurrency(request.currency());
        fakeDiscount.setLastDetectedAt(detectedAt);
    }

    public FakeDiscountResponse toResponse(FakeDiscount fakeDiscount, ProductResponse product, SiteResponse site,
                                           UserResponse reviewer) {
        List<FakeDiscountType> types = new ArrayList<>();
        if (fakeDiscount.isPriceRaisedBeforeDiscount()) {
            types.add(FakeDiscountType.PRICE_RAISED_BEFORE_DISCOUNT);
        }
        if (fakeDiscount.isInflatedOldPrice()) {
            types.add(FakeDiscountType.INFLATED_OLD_PRICE);
        }
        FakeDiscountResponse.Evidence evidence = new FakeDiscountResponse.Evidence(
                fakeDiscount.getPromotion().getId(), fakeDiscount.getPromotionStartedAt(),
                fakeDiscount.getPromotionAmount(), fakeDiscount.getClaimedOldAmount(),
                fakeDiscount.getClaimedDiscountPercent(), fakeDiscount.getRealDiscountPercent(),
                fakeDiscount.getLowestPriceBefore(), fakeDiscount.getHighestPriceBefore(),
                fakeDiscount.getPriceBeforeRaise(), fakeDiscount.getRaisedPrice(), fakeDiscount.getRaisePercent(),
                fakeDiscount.getRaisedAt(), fakeDiscount.getObservationsBefore(), fakeDiscount.getCurrency());
        FakeDiscountResponse.Review review = fakeDiscount.getStatus() == FakeDiscountStatus.REVIEWED
                ? new FakeDiscountResponse.Review(fakeDiscount.getReviewedAt(), reviewer, fakeDiscount.getReviewNote())
                : null;
        return new FakeDiscountResponse(fakeDiscount.getId(), fakeDiscount.getStatus(), types, product, site,
                evidence, fakeDiscount.getDetectionsCount(), fakeDiscount.getFirstPromotionStartedAt(),
                fakeDiscount.getDetectedAt(), fakeDiscount.getLastDetectedAt(), review);
    }
}
