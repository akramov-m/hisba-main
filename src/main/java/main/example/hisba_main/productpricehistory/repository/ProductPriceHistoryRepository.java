package main.example.hisba_main.productpricehistory.repository;

import main.example.hisba_main.productpricehistory.dto.PriceObservation;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryItem;
import main.example.hisba_main.productpricehistory.dto.ProductPriceObservation;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;
import jakarta.persistence.QueryHint;
import org.hibernate.jpa.HibernateHints;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

@Repository
public interface ProductPriceHistoryRepository extends JpaRepository<ProductPriceHistory, UUID> {

    String LATEST_ON_SALE = """
            with latest as (
                select p.id as product_id, p.site_id, l.scraped_at, l.amount, l.old_amount, l.currency,
                       l.availability, d.discount
                from products p
                join lateral (select h.scraped_at, h.amount, h.old_amount, h.discount_percent, h.currency,
                                     h.availability
                              from products_price_history h
                              where h.product_id = p.id
                                and h.scraped_at <= :at
                              order by h.scraped_at desc
                              limit 1) l on true
                cross join lateral (select case
                                               when l.discount_percent > 0 then l.discount_percent
                                               when l.old_amount > l.amount
                                                   then round((l.old_amount - l.amount) * 100 / l.old_amount, 2)
                                           end as discount) d
                where d.discount is not null
                  and d.discount >= :minDiscount
                  and (cast(:siteId as uuid) is null or p.site_id = cast(:siteId as uuid))
                  and (cast(:brandId as uuid) is null or p.brand_id = cast(:brandId as uuid))
                  and (:q = '' or strpos(lower(p.name), lower(:q)) > 0)
            )
            """;

    String PROMOTIONS = """
            , promotions as (
                select l.*, s.id as promotion_id, s.scraped_at as started_at
                from latest l
                cross join lateral (select h.id, h.scraped_at
                                    from products_price_history h
                                    where h.product_id = l.product_id
                                      and h.scraped_at <= l.scraped_at
                                      and h.scraped_at > coalesce(
                                              (select max(n.scraped_at)
                                               from products_price_history n
                                               where n.product_id = l.product_id
                                                 and n.scraped_at < l.scraped_at
                                                 and not coalesce(n.discount_percent > 0 or n.old_amount > n.amount,
                                                                  false)),
                                              '-infinity')
                                    order by h.scraped_at
                                    limit 1) s
            )
            """;

    @NativeQuery(LATEST_ON_SALE + PROMOTIONS + """
            select o.promotion_id as "promotionId", o.product_id as "productId", o.site_id as "siteId",
                   o.started_at as "startedAt", o.scraped_at as "lastSeenAt", o.amount as "amount",
                   o.old_amount as "oldAmount", o.discount as "discountPercent", o.currency as "currency",
                   o.availability as "availability"
            from promotions o
            order by case when :sort = 'DISCOUNT' then o.discount end desc nulls last,
                     case when :sort = 'NEWEST' then o.started_at end desc nulls last,
                     case when :sort = 'PRICE_ASC' then o.amount end asc nulls last,
                     case when :sort = 'PRICE_DESC' then o.amount end desc nulls last,
                     o.discount desc, o.product_id
            limit :limit offset :offset""")
    List<PromotionView> findActivePromotions(@Param("at") Instant at, @Param("siteId") UUID siteId,
                                             @Param("brandId") UUID brandId, @Param("q") String q,
                                             @Param("minDiscount") BigDecimal minDiscount,
                                             @Param("sort") String sort, @Param("limit") int limit,
                                             @Param("offset") long offset);

    @NativeQuery(LATEST_ON_SALE + "select count(*) from latest")
    long countActivePromotions(@Param("at") Instant at, @Param("siteId") UUID siteId,
                               @Param("brandId") UUID brandId, @Param("q") String q,
                               @Param("minDiscount") BigDecimal minDiscount);

    String SITE_PROMOTIONS = """
            with observed as (
                select h.id, h.product_id, h.scraped_at,
                       coalesce(h.discount_percent > 0 or h.old_amount > h.amount, false) as on_sale,
                       lag(coalesce(h.discount_percent > 0 or h.old_amount > h.amount, false))
                           over (partition by h.product_id order by h.scraped_at) as previous_on_sale
                from products_price_history h
                join products p on p.id = h.product_id
                where p.site_id = :siteId
                  and h.scraped_at < :to
                  and (cast(:brandId as uuid) is null or p.brand_id = cast(:brandId as uuid))
                  and (:q = '' or strpos(lower(p.name), lower(:q)) > 0)
            ),
            changes as (
                select o.id, o.product_id, o.scraped_at, o.on_sale,
                       lead(o.scraped_at) over (partition by o.product_id order by o.scraped_at) as next_change_at
                from observed o
                where o.on_sale <> coalesce(o.previous_on_sale, false)
            ),
            promotions as (
                select c.id as promotion_id, c.product_id, c.scraped_at as started_at,
                       c.next_change_at as ended_at, l.scraped_at as last_seen_at, l.amount, l.old_amount,
                       l.currency, l.availability, d.discount
                from changes c
                cross join lateral (select h.scraped_at, h.amount, h.old_amount, h.discount_percent, h.currency,
                                           h.availability
                                    from products_price_history h
                                    where h.product_id = c.product_id
                                      and h.scraped_at < coalesce(c.next_change_at, :to)
                                    order by h.scraped_at desc
                                    limit 1) l
                cross join lateral (select case
                                               when l.discount_percent > 0 then l.discount_percent
                                               when l.old_amount > l.amount
                                                   then round((l.old_amount - l.amount) * 100 / l.old_amount, 2)
                                           end as discount) d
                where c.on_sale
                  and (c.next_change_at is null or c.next_change_at >= :from)
                  and (:status = '' or (:status = 'ACTIVE') = (c.next_change_at is null))
                  and d.discount >= :minDiscount
            )
            """;

    @NativeQuery(SITE_PROMOTIONS + """
            select o.promotion_id as "promotionId", o.product_id as "productId", cast(:siteId as uuid) as "siteId",
                   o.started_at as "startedAt", o.ended_at as "endedAt", o.last_seen_at as "lastSeenAt",
                   o.amount as "amount", o.old_amount as "oldAmount", o.discount as "discountPercent",
                   o.currency as "currency", o.availability as "availability", count(*) over () as "total"
            from promotions o
            order by case when :sort = 'DISCOUNT' then o.discount end desc nulls last,
                     case when :sort = 'NEWEST' then o.started_at end desc nulls last,
                     case when :sort = 'PRICE_ASC' then o.amount end asc nulls last,
                     case when :sort = 'PRICE_DESC' then o.amount end desc nulls last,
                     o.discount desc, o.product_id, o.started_at
            limit :limit offset :offset""")
    List<PeriodPromotionView> findSitePromotions(@Param("siteId") UUID siteId, @Param("from") Instant from,
                                                 @Param("to") Instant to, @Param("brandId") UUID brandId,
                                                 @Param("q") String q, @Param("minDiscount") BigDecimal minDiscount,
                                                 @Param("status") String status, @Param("sort") String sort,
                                                 @Param("limit") int limit, @Param("offset") long offset);

    @NativeQuery(SITE_PROMOTIONS + "select count(*) from promotions")
    long countSitePromotions(@Param("siteId") UUID siteId, @Param("from") Instant from, @Param("to") Instant to,
                             @Param("brandId") UUID brandId, @Param("q") String q,
                             @Param("minDiscount") BigDecimal minDiscount, @Param("status") String status);

    @NativeQuery("""
            select p.brand_id as "brandId",
                   count(*) as "pricedProducts",
                   count(d.discount) as "onSaleProducts",
                   avg(d.discount) as "averageDiscountPercent",
                   count(*) filter (where l.availability = 'OUT_OF_STOCK') as "outOfStockProducts"
            from products p
            join lateral (select h.amount, h.old_amount, h.discount_percent, h.availability
                          from products_price_history h
                          where h.product_id = p.id
                            and h.scraped_at < :at
                          order by h.scraped_at desc
                          limit 1) l on true
            cross join lateral (select case
                                           when l.discount_percent > 0 then l.discount_percent
                                           when l.old_amount > l.amount
                                               then (l.old_amount - l.amount) * 100 / l.old_amount
                                       end as discount) d
            where p.site_id = :siteId
              and p.brand_id is not null
            group by p.brand_id""")
    List<BrandPriceSnapshotView> findBrandPriceSnapshot(@Param("siteId") UUID siteId, @Param("at") Instant at);

    @NativeQuery("""
            with period_rows as (
                select h.product_id, p.brand_id, h.amount, h.scraped_at,
                       coalesce(h.discount_percent > 0 or h.old_amount > h.amount, false) as on_sale
                from products_price_history h
                join products p on p.id = h.product_id
                where p.site_id = :siteId
                  and p.brand_id is not null
                  and h.scraped_at >= :from
                  and h.scraped_at < :to
            ),
            previous_rows as (
                select p.id as product_id, p.brand_id, b.amount, b.scraped_at,
                       coalesce(b.discount_percent > 0 or b.old_amount > b.amount, false) as on_sale
                from products p
                join lateral (select h.amount, h.old_amount, h.discount_percent, h.scraped_at
                              from products_price_history h
                              where h.product_id = p.id
                                and h.scraped_at < :from
                              order by h.scraped_at desc
                              limit 1) b on true
                where p.site_id = :siteId
                  and p.brand_id is not null
            ),
            ordered as (
                select r.brand_id, r.scraped_at, r.amount, r.on_sale,
                       lag(r.amount) over w as previous_amount,
                       lag(r.on_sale) over w as previous_on_sale
                from (select * from period_rows union all select * from previous_rows) r
                window w as (partition by r.product_id order by r.scraped_at)
            )
            select o.brand_id as "brandId",
                   count(*) filter (where o.amount > o.previous_amount) as "up",
                   count(*) filter (where o.amount < o.previous_amount) as "down",
                   count(*) filter (where o.on_sale and not coalesce(o.previous_on_sale, false)) as "promotionsStarted"
            from ordered o
            where o.scraped_at >= :from
            group by o.brand_id""")
    List<BrandPriceActivityView> findBrandPriceActivity(@Param("siteId") UUID siteId, @Param("from") Instant from,
                                                        @Param("to") Instant to);

    @Query("""
            select h.product.id as productId, h.product.site.id as siteId
            from ProductPriceHistory h
            where h.id = :id""")
    Optional<PriceRowOwnerView> findOwnerById(@Param("id") UUID id);

    @Query("""
            select new main.example.hisba_main.productpricehistory.dto.PriceObservation(
                h.id, h.scrapedAt, h.amount, h.oldAmount, h.discountPercent, h.currency, h.availability)
            from ProductPriceHistory h
            where h.product.id = :productId
            order by h.scrapedAt""")
    List<PriceObservation> findObservations(@Param("productId") UUID productId);

    @QueryHints(@QueryHint(name = HibernateHints.HINT_FETCH_SIZE, value = "2000"))
    @Query("""
            select new main.example.hisba_main.productpricehistory.dto.ProductPriceObservation(
                p.id, p.site.id, h.id, h.scrapedAt, h.amount, h.oldAmount, h.discountPercent, h.currency,
                h.availability)
            from ProductPriceHistory h
            join h.product p
            order by p.id, h.scrapedAt""")
    Stream<ProductPriceObservation> streamAllObservations();

    @Query("select max(h.createdAt) from ProductPriceHistory h")
    Optional<Instant> findLastCreatedAt();

    boolean existsByProductIdAndScrapedAt(UUID productId, Instant scrapedAt);

    @NativeQuery("""
            select count(*) as "pricedProducts",
                   count(d.discount) as "onSaleProducts",
                   avg(d.discount) as "averageDiscountPercent",
                   count(*) filter (where l.availability = 'OUT_OF_STOCK') as "outOfStockProducts"
            from products p
            join lateral (select h.amount, h.old_amount, h.discount_percent, h.availability
                          from products_price_history h
                          where h.product_id = p.id
                            and h.scraped_at < :at
                          order by h.scraped_at desc
                          limit 1) l on true
            cross join lateral (select case
                                           when l.discount_percent > 0 then l.discount_percent
                                           when l.old_amount > l.amount
                                               then (l.old_amount - l.amount) * 100 / l.old_amount
                                       end as discount) d
            where p.site_id = :siteId""")
    PriceSnapshotView findPriceSnapshot(@Param("siteId") UUID siteId, @Param("at") Instant at);

    @NativeQuery("""
            with period_rows as (
                select h.product_id, h.amount, h.scraped_at
                from products_price_history h
                join products p on p.id = h.product_id
                where p.site_id = :siteId
                  and h.scraped_at >= :from
                  and h.scraped_at < :to
            ),
            previous_rows as (
                select b.product_id, b.amount, b.scraped_at
                from products p
                join lateral (select h.product_id, h.amount, h.scraped_at
                              from products_price_history h
                              where h.product_id = p.id
                                and h.scraped_at < :from
                              order by h.scraped_at desc
                              limit 1) b on true
                where p.site_id = :siteId
            ),
            ordered as (
                select r.scraped_at, r.amount,
                       lag(r.amount) over (partition by r.product_id order by r.scraped_at) as previous_amount
                from (select * from period_rows union all select * from previous_rows) r
            )
            select count(*) filter (where o.amount > o.previous_amount) as "up",
                   count(*) filter (where o.amount < o.previous_amount) as "down"
            from ordered o
            where o.scraped_at >= :from""")
    PriceChangeView countPriceChanges(@Param("siteId") UUID siteId, @Param("from") Instant from,
                                      @Param("to") Instant to);

    @NativeQuery("""
            with period_rows as (
                select h.product_id, h.amount, h.scraped_at
                from products_price_history h
                where h.scraped_at >= :from
                  and h.scraped_at < :to
            ),
            previous_rows as (
                select b.product_id, b.amount, b.scraped_at
                from (select distinct r.product_id from period_rows r) p
                join lateral (select h.product_id, h.amount, h.scraped_at
                              from products_price_history h
                              where h.product_id = p.product_id
                                and h.scraped_at < :from
                              order by h.scraped_at desc
                              limit 1) b on true
            ),
            ordered as (
                select r.scraped_at, r.amount,
                       lag(r.amount) over (partition by r.product_id order by r.scraped_at) as previous_amount
                from (select * from period_rows union all select * from previous_rows) r
            )
            select count(*) filter (where o.amount > o.previous_amount) as "up",
                   count(*) filter (where o.amount < o.previous_amount) as "down"
            from ordered o
            where o.scraped_at >= :from""")
    PriceChangeView countAllPriceChanges(@Param("from") Instant from, @Param("to") Instant to);

    @NativeQuery("""
            select p.site_id as "siteId",
                   count(*) as "pricedProducts",
                   count(d.discount) as "onSaleProducts",
                   avg(d.discount) as "averageDiscountPercent"
            from products p
            join lateral (select h.amount, h.old_amount, h.discount_percent
                          from products_price_history h
                          where h.product_id = p.id
                            and h.scraped_at < :at
                          order by h.scraped_at desc
                          limit 1) l on true
            cross join lateral (select case
                                           when l.discount_percent > 0 then l.discount_percent
                                           when l.old_amount > l.amount
                                               then (l.old_amount - l.amount) * 100 / l.old_amount
                                       end as discount) d
            group by p.site_id""")
    List<SitePromotionView> findPromotionsBySite(@Param("at") Instant at);

    @NativeQuery("""
            with observed as (
                select h.product_id,
                       h.scraped_at,
                       cast(h.scraped_at at time zone :zone as date) as day,
                       case
                           when h.discount_percent > 0 then h.discount_percent
                           when h.old_amount > h.amount then (h.old_amount - h.amount) * 100 / h.old_amount
                       end as discount
                from products_price_history h
                join products p on p.id = h.product_id
                where p.site_id = :siteId
                  and h.scraped_at >= :from
                  and h.scraped_at < :to
            ),
            daily as (
                select distinct on (o.product_id, o.day) o.day, o.discount
                from observed o
                order by o.product_id, o.day, o.scraped_at desc
            )
            select d.day as "day",
                   count(*) as "observedProducts",
                   count(d.discount) as "onSaleProducts",
                   avg(d.discount) as "averageDiscountPercent"
            from daily d
            group by d.day
            order by d.day""")
    List<DailyPromotionView> findDailyPromotions(@Param("siteId") UUID siteId, @Param("from") Instant from,
                                                 @Param("to") Instant to, @Param("zone") String zone);

    @Query("""
            select new main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryItem(
                h.scrapedAt, h.amount, h.oldAmount, h.discountPercent, h.currency, h.availability)
            from ProductPriceHistory h
            where h.product.id = :productId
              and h.scrapedAt >= :from
              and h.scrapedAt <= :to
            order by h.scrapedAt""")
    List<ProductPriceHistoryItem> findItems(@Param("productId") UUID productId,
                                            @Param("from") Instant from,
                                            @Param("to") Instant to);
}
