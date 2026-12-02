package main.example.hisba_main.fakediscount.repository;

import main.example.hisba_main.fakediscount.entity.FakeDiscount;
import main.example.hisba_main.fakediscount.entity.FakeDiscountStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FakeDiscountRepository extends JpaRepository<FakeDiscount, UUID> {

    Optional<FakeDiscount> findByProductIdAndStatus(UUID productId, FakeDiscountStatus status);

    @Query("select max(f.promotionStartedAt) from FakeDiscount f where f.product.id = :productId")
    Optional<Instant> findLastPromotionStartedAt(@Param("productId") UUID productId);

    @Query("""
            select f from FakeDiscount f
            where (:status is null or f.status = :status)
              and (:siteId is null or f.site.id = :siteId)
              and (:priceRaised = false or f.priceRaisedBeforeDiscount = true)
              and (:inflatedOldPrice = false or f.inflatedOldPrice = true)
            order by f.lastDetectedAt desc, f.id""")
    Page<FakeDiscount> search(@Param("status") FakeDiscountStatus status, @Param("siteId") UUID siteId,
                              @Param("priceRaised") boolean priceRaised,
                              @Param("inflatedOldPrice") boolean inflatedOldPrice, Pageable pageable);
}
