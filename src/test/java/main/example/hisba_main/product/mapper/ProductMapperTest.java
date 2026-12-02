package main.example.hisba_main.product.mapper;

import main.example.hisba_main.brand.entity.Brand;
import main.example.hisba_main.product.dto.ProductCreateRequest;
import main.example.hisba_main.product.entity.Product;
import main.example.hisba_main.site.entity.Site;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProductMapperTest {

    private final ProductMapper mapper = new ProductMapper();

    @Test
    void mapsAllFieldsAndLinksSite() {
        ProductCreateRequest dto = new ProductCreateRequest();
        dto.setExternalId(" 111799 ");
        dto.setName(" Zalman Z10 DS ");
        dto.setModel("Z10 DS");
        dto.setCategory("Корпуса");
        dto.setUrl("https://openshop.uz/shop/product/111799");
        dto.setImageUrl("https://asset.openshop.uz/image.png");
        dto.setAttributes(Map.of("top_category", "Компьютерная техника"));
        Site site = new Site();
        Brand brand = new Brand();
        Instant scrapedAt = Instant.parse("2026-11-26T22:00:00Z");

        Product product = mapper.toEntity(dto, site, brand, scrapedAt);

        assertThat(product.getSite()).isSameAs(site);
        assertThat(product.getExternalId()).isEqualTo("111799");
        assertThat(product.getName()).isEqualTo("Zalman Z10 DS");
        assertThat(product.getModel()).isEqualTo("Z10 DS");
        assertThat(product.getCategory()).isEqualTo("Корпуса");
        assertThat(product.getUrl()).isEqualTo("https://openshop.uz/shop/product/111799");
        assertThat(product.getNormalizedUrl()).isEqualTo("openshop.uz/shop/product/111799");
        assertThat(product.getImageUrl()).isEqualTo("https://asset.openshop.uz/image.png");
        assertThat(product.getAttributes()).containsEntry("top_category", "Компьютерная техника");
        assertThat(product.getLastScrapedAt()).isEqualTo(scrapedAt);
        assertThat(product.getFirstScrapedAt()).isEqualTo(scrapedAt);
        assertThat(product.getBrand()).isSameAs(brand);
    }

    @Test
    void nullAttributesBecomeEmptyMap() {
        ProductCreateRequest dto = new ProductCreateRequest();
        dto.setExternalId("1");
        dto.setName("x");
        dto.setAttributes(null);

        assertThat(mapper.toEntity(dto, new Site(), null, Instant.now()).getAttributes()).isEmpty();
    }

    @Test
    void applyUpdate_refreshesChangedFieldsAndLastScrapedAt() {
        Instant first = Instant.parse("2026-11-26T22:00:00Z");
        Instant later = Instant.parse("2026-12-01T22:00:00Z");
        ProductCreateRequest created = new ProductCreateRequest();
        created.setExternalId("1");
        created.setName("Old name");
        created.setUrl("https://openshop.uz/p/1");
        created.setCategory("Корпуса");
        Product product = mapper.toEntity(created, new Site(), null, first);

        ProductCreateRequest crawled = new ProductCreateRequest();
        crawled.setExternalId("1");
        crawled.setName(" New name ");
        crawled.setUrl("https://www.openshop.uz/p/1-new/");
        crawled.setImageUrl("https://asset/x.png");

        boolean changed = mapper.applyUpdate(product, crawled, null, later);

        assertThat(changed).isTrue();
        assertThat(product.getName()).isEqualTo("New name");
        assertThat(product.getUrl()).isEqualTo("https://www.openshop.uz/p/1-new/");
        assertThat(product.getNormalizedUrl()).isEqualTo("openshop.uz/p/1-new");
        assertThat(product.getImageUrl()).isEqualTo("https://asset/x.png");
        assertThat(product.getCategory()).isEqualTo("Корпуса");
        assertThat(product.getLastScrapedAt()).isEqualTo(later);
        assertThat(product.getFirstScrapedAt()).isEqualTo(first);
    }

    @Test
    void applyUpdate_neverWipesFieldsWithMissingValues() {
        Instant first = Instant.parse("2026-11-26T22:00:00Z");
        ProductCreateRequest created = new ProductCreateRequest();
        created.setExternalId("1");
        created.setName("Name");
        created.setModel("Z10 DS");
        created.setCategory("Корпуса");
        created.setAttributes(Map.of("k", "v"));
        Product product = mapper.toEntity(created, new Site(), null, first);

        ProductCreateRequest sparse = new ProductCreateRequest();
        sparse.setExternalId("1");
        sparse.setName("Name");
        sparse.setModel(" ");

        boolean changed = mapper.applyUpdate(product, sparse, null, first);

        assertThat(changed).isFalse();
        assertThat(product.getModel()).isEqualTo("Z10 DS");
        assertThat(product.getCategory()).isEqualTo("Корпуса");
        assertThat(product.getAttributes()).containsEntry("k", "v");
    }
}
