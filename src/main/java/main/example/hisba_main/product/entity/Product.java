package main.example.hisba_main.product.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import main.example.hisba_main.brand.entity.Brand;
import main.example.hisba_main.common.entity.BaseEntity;
import main.example.hisba_main.site.entity.Site;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "products",
        uniqueConstraints = @UniqueConstraint(name = "uk_products_site_external_id",
                columnNames = {"site_id", "external_id"}),
        indexes = {
                @Index(name = "idx_products_brand_id", columnList = "brand_id"),
                @Index(name = "idx_products_site_brand", columnList = "site_id, brand_id"),
                @Index(name = "idx_products_site_normalized_url", columnList = "site_id, normalized_url"),
                @Index(name = "idx_products_category", columnList = "category")
        })
@Getter
@Setter
@NoArgsConstructor
public class Product extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    @Column(name = "external_id", nullable = false, length = 128)
    private String externalId;

    @Column(name = "name", nullable = false, length = 1024)
    private String name;

    @Column(name = "model")
    private String model;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "brand_id", nullable = true)
    private Brand brand;

    @Column(name = "category")
    private String category;

    @Column(name = "url", length = 2048)
    private String url;

    @Column(name = "normalized_url", length = 2048)
    private String normalizedUrl;

    @Column(name = "image_url", length = 2048)
    private String imageUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attributes", columnDefinition = "jsonb")
    private Map<String, String> attributes = new HashMap<>();

    @Column(name = "first_scraped_at", nullable = false)
    private Instant firstScrapedAt;

    @Column(name = "last_scraped_at")
    private Instant lastScrapedAt;
}
