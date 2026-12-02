package main.example.hisba_main.product.repository;

import main.example.hisba_main.brand.dto.BrandResponse;
import main.example.hisba_main.product.dto.ProductResponse;
import main.example.hisba_main.product.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductRepository extends JpaRepository<Product, UUID> {

    @Query("select p.id from Product p where p.site.id = :siteId and p.externalId = :externalId")
    Optional<UUID> findIdBySiteIdAndExternalId(@Param("siteId") UUID siteId,
                                               @Param("externalId") String externalId);

    @Query("""
            select new main.example.hisba_main.brand.dto.BrandResponse(b.id, b.name, b.imageUrl)
            from Brand b
            where exists (select 1 from Product p where p.brand = b and p.site.id = :siteId)
            order by b.normalizedName""")
    List<BrandResponse> findBrandsBySiteId(@Param("siteId") UUID siteId);

    @NativeQuery("""
            select count(*) as "total",
                   count(*) filter (where p.first_scraped_at >= :from) as "added"
            from products p
            where p.site_id = :siteId
              and p.first_scraped_at < :to""")
    CountStatsView countProducts(@Param("siteId") UUID siteId, @Param("from") Instant from, @Param("to") Instant to);

    @NativeQuery("""
            select count(*) as "total",
                   count(*) filter (where b.first_seen_at >= :from) as "added"
            from (select p.brand_id, min(p.first_scraped_at) as first_seen_at
                  from products p
                  where p.site_id = :siteId
                    and p.brand_id is not null
                    and p.first_scraped_at < :to
                  group by p.brand_id) b""")
    CountStatsView countBrands(@Param("siteId") UUID siteId, @Param("from") Instant from, @Param("to") Instant to);

    @NativeQuery("""
            select b.id as "brandId", b.name as "name", b.image_url as "imageUrl",
                   count(*) as "total",
                   count(*) filter (where p.first_scraped_at >= :from) as "added"
            from products p
            join brands b on b.id = p.brand_id
            where p.site_id = :siteId
              and p.first_scraped_at < :to
            group by b.id, b.name, b.image_url""")
    List<BrandProductCountView> countProductsByBrand(@Param("siteId") UUID siteId, @Param("from") Instant from,
                                                     @Param("to") Instant to);

    @Query("""
            select new main.example.hisba_main.product.dto.ProductResponse(
                p.id, s.code, s.name, p.name, b.name, p.model, p.category, p.url, p.imageUrl)
            from Product p
            join p.site s
            left join p.brand b
            where p.id = :id""")
    Optional<ProductResponse> findResponseById(@Param("id") UUID id);

    @Query("""
            select new main.example.hisba_main.product.dto.ProductResponse(
                p.id, s.code, s.name, p.name, b.name, p.model, p.category, p.url, p.imageUrl)
            from Product p
            join p.site s
            left join p.brand b
            where p.id in :ids""")
    List<ProductResponse> findResponsesByIds(@Param("ids") Collection<UUID> ids);

    @Query("""
            select new main.example.hisba_main.product.dto.ProductResponse(
                p.id, s.code, s.name, p.name, b.name, p.model, p.category, p.url, p.imageUrl)
            from Product p
            join p.site s
            left join p.brand b
            where s.id = :siteId and p.externalId = :externalId""")
    Optional<ProductResponse> findResponseBySiteIdAndExternalId(@Param("siteId") UUID siteId,
                                                                @Param("externalId") String externalId);

    @Query("""
            select new main.example.hisba_main.product.dto.ProductResponse(
                p.id, s.code, s.name, p.name, b.name, p.model, p.category, p.url, p.imageUrl)
            from Product p
            join p.site s
            left join p.brand b
            where s.id = :siteId and p.normalizedUrl = :normalizedUrl
            order by p.lastScrapedAt desc nulls last, p.id
            limit 1""")
    Optional<ProductResponse> findResponseBySiteIdAndNormalizedUrl(@Param("siteId") UUID siteId,
                                                                   @Param("normalizedUrl") String normalizedUrl);

    @NativeQuery("""
            with candidates as (
                select p.id, p.site_id, p.brand_id, p.name, p.model, p.category, p.url, p.image_url,
                       upper(regexp_replace(coalesce(p.model, ''), '[\s./-]', '', 'g')) as model_key,
                       upper(regexp_replace(p.name, '[\s./-]', '', 'g')) as name_key
                from products p
                where cast(:siteId as uuid) is null or p.site_id = cast(:siteId as uuid)
            ), matched as (
                select c.*,
                       case
                           when :model = '' then 0
                           when c.model_key = :model then 3
                           when exists (select 1
                                        from regexp_split_to_table(c.name, '[\s,;()"«»]+') t
                                        where upper(regexp_replace(t, '[./-]', '', 'g')) = :model) then 2
                           when length(:model) >= :minPartialLength
                                and (strpos(c.model_key, :model) > 0
                                     or (length(c.model_key) >= :minPartialLength and strpos(:model, c.model_key) > 0)
                                     or strpos(c.name_key, :model) > 0) then 1
                           else 0
                       end as model_match,
                       case when :name = '' then 0 else cast(similarity(c.name, :name) as float8) end as name_similarity
                from candidates c
            )
            select m.id as "id", s.code as "siteCode", s.name as "siteName", m.name as "name",
                   m.brand_id as "brandId", b.name as "brand", m.model as "model", m.category as "category",
                   m.url as "url", m.image_url as "imageUrl",
                   m.model_match as "modelMatch", m.name_similarity as "nameSimilarity"
            from matched m
            join sites s on s.id = m.site_id
            left join brands b on b.id = m.brand_id
            where m.model_match > 0 or m.name_similarity >= :minNameSimilarity
            order by m.model_match desc, m.name_similarity desc, m.id
            limit :candidateLimit""")
    List<ProductSearchCandidateView> findSearchCandidates(@Param("siteId") UUID siteId,
                                                          @Param("model") String model,
                                                          @Param("name") String name,
                                                          @Param("minPartialLength") int minPartialLength,
                                                          @Param("minNameSimilarity") double minNameSimilarity,
                                                          @Param("candidateLimit") int candidateLimit);
}
