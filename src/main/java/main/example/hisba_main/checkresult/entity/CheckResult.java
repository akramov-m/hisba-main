package main.example.hisba_main.checkresult.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import main.example.hisba_main.common.entity.BaseEntity;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "check_results",
        indexes = {
                @Index(name = "idx_check_results_checked_at", columnList = "checked_at desc"),
                @Index(name = "idx_check_results_product_id", columnList = "product_id"),
                @Index(name = "idx_check_results_verdict", columnList = "verdict")
        })
@Getter
@Setter
@NoArgsConstructor
public class CheckResult extends BaseEntity {

    @Column(name = "source", nullable = false, length = 16)
    private String source;

    @Column(name = "verdict", nullable = false, length = 32)
    private String verdict;

    @Column(name = "site_code", length = 64)
    private String siteCode;

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "currency", length = 3)
    private String currency;

    @Column(name = "needs_review", nullable = false)
    private boolean needsReview;

    @Column(name = "image_sha256", length = 64)
    private String imageSha256;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "claim", columnDefinition = "jsonb")
    private Map<String, Object> claim;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "analysis", columnDefinition = "jsonb")
    private Map<String, Object> analysis;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "rules", columnDefinition = "jsonb")
    private List<Map<String, Object>> rules;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extraction", columnDefinition = "jsonb")
    private Map<String, Object> extraction;
}
