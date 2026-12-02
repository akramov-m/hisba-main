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
}
