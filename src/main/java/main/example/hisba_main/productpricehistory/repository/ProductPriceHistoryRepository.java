package main.example.hisba_main.productpricehistory.repository;

import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryItem;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface ProductPriceHistoryRepository extends JpaRepository<ProductPriceHistory, UUID> {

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
