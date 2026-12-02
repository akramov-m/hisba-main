package main.example.hisba_main.productpricehistory.entity;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import main.example.hisba_main.common.entity.BaseEntity;
import main.example.hisba_main.product.entity.Product;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "products_price_history",
        uniqueConstraints = @UniqueConstraint(name = "uk_price_history_product_scraped_at",
                columnNames = {"product_id", "scraped_at"}),
        indexes = {
                @Index(name = "idx_price_history_scraped_at", columnList = "scraped_at"),
                @Index(name = "idx_price_history_created_at", columnList = "created_at")
        },
        check = {
                @CheckConstraint(name = "ck_price_history_amount_positive", constraint = "amount > 0"),
                @CheckConstraint(name = "ck_price_history_old_amount_positive",
                        constraint = "old_amount IS NULL OR old_amount > 0"),
                @CheckConstraint(name = "ck_price_history_discount_range",
                        constraint = "discount_percent IS NULL OR discount_percent BETWEEN 0 AND 100")
        })
@Getter
@Setter
@NoArgsConstructor
public class ProductPriceHistory extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "old_amount", precision = 19, scale = 2)
    private BigDecimal oldAmount;

    @Column(name = "discount_percent", precision = 5, scale = 2)
    private BigDecimal discountPercent;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "availability", nullable = false, length = 32)
    private Availability availability = Availability.UNKNOWN;

    @Column(name = "scraped_at", nullable = false)
    private Instant scrapedAt;
}
