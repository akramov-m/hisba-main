package main.example.hisba_main.fakediscount.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import main.example.hisba_main.common.entity.BaseEntity;
import main.example.hisba_main.product.entity.Product;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;
import main.example.hisba_main.site.entity.Site;
import main.example.hisba_main.user.entity.User;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "fake_discounts",
        uniqueConstraints = @UniqueConstraint(name = "uk_fake_discounts_promotion", columnNames = "promotion_id"),
        indexes = {
                @Index(name = "idx_fake_discounts_status_last_detected", columnList = "status, last_detected_at"),
                @Index(name = "idx_fake_discounts_site", columnList = "site_id"),
                @Index(name = "idx_fake_discounts_product", columnList = "product_id")
        })
@Getter
@Setter
@NoArgsConstructor
public class FakeDiscount extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private FakeDiscountStatus status = FakeDiscountStatus.NEW;

    @Column(name = "price_raised_before_discount", nullable = false)
    private boolean priceRaisedBeforeDiscount;

    @Column(name = "inflated_old_price", nullable = false)
    private boolean inflatedOldPrice;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "promotion_id", nullable = false)
    private ProductPriceHistory promotion;

    @Column(name = "promotion_started_at", nullable = false)
    private Instant promotionStartedAt;

    @Column(name = "promotion_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal promotionAmount;

    @Column(name = "claimed_old_amount", precision = 19, scale = 2)
    private BigDecimal claimedOldAmount;

    @Column(name = "claimed_discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal claimedDiscountPercent;

    @Column(name = "real_discount_percent", nullable = false, precision = 9, scale = 2)
    private BigDecimal realDiscountPercent;

    @Column(name = "lowest_price_before", nullable = false, precision = 19, scale = 2)
    private BigDecimal lowestPriceBefore;

    @Column(name = "highest_price_before", nullable = false, precision = 19, scale = 2)
    private BigDecimal highestPriceBefore;

    @Column(name = "price_before_raise", precision = 19, scale = 2)
    private BigDecimal priceBeforeRaise;

    @Column(name = "raised_price", precision = 19, scale = 2)
    private BigDecimal raisedPrice;

    @Column(name = "raise_percent", precision = 9, scale = 2)
    private BigDecimal raisePercent;

    @Column(name = "raised_at")
    private Instant raisedAt;

    @Column(name = "observations_before", nullable = false)
    private int observationsBefore;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "detections_count", nullable = false)
    private int detectionsCount;

    @Column(name = "first_promotion_started_at", nullable = false)
    private Instant firstPromotionStartedAt;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Column(name = "last_detected_at", nullable = false)
    private Instant lastDetectedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "review_note", length = 2000)
    private String reviewNote;
}
