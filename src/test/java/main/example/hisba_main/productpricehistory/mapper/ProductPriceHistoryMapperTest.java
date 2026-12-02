package main.example.hisba_main.productpricehistory.mapper;

import main.example.hisba_main.product.entity.Product;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryCreateRequest;
import main.example.hisba_main.productpricehistory.entity.Availability;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ProductPriceHistoryMapperTest {

    private final ProductPriceHistoryMapper mapper = new ProductPriceHistoryMapper();

    @Test
    void mapsPriceExactlyAndLinksProduct() {
        ProductPriceHistoryCreateRequest dto = new ProductPriceHistoryCreateRequest();
        dto.setAmount(new BigDecimal("1126000"));
        dto.setOldAmount(new BigDecimal("2616000"));
        dto.setDiscountPercent(new BigDecimal("56.96"));
        dto.setCurrency("UZS");
        dto.setAvailability("in_stock");
        Product product = new Product();
        Instant scrapedAt = Instant.parse("2026-11-26T22:00:00Z");

        ProductPriceHistory history = mapper.toEntity(dto, product, scrapedAt);

        assertThat(history.getProduct()).isSameAs(product);
        assertThat(history.getAmount()).isEqualTo(new BigDecimal("1126000"));
        assertThat(history.getOldAmount()).isEqualTo(new BigDecimal("2616000"));
        assertThat(history.getDiscountPercent()).isEqualTo(new BigDecimal("56.96"));
        assertThat(history.getCurrency()).isEqualTo("UZS");
        assertThat(history.getAvailability()).isEqualTo(Availability.IN_STOCK);
        assertThat(history.getScrapedAt()).isEqualTo(scrapedAt);
    }

    @Test
    void mapsAvailabilityVariants() {
        assertThat(mapper.toAvailability("in_stock")).isEqualTo(Availability.IN_STOCK);
        assertThat(mapper.toAvailability(" In Stock ")).isEqualTo(Availability.IN_STOCK);
        assertThat(mapper.toAvailability("out-of-stock")).isEqualTo(Availability.OUT_OF_STOCK);
        assertThat(mapper.toAvailability("preorder")).isEqualTo(Availability.PRE_ORDER);
        assertThat(mapper.toAvailability("something")).isEqualTo(Availability.UNKNOWN);
        assertThat(mapper.toAvailability(null)).isEqualTo(Availability.UNKNOWN);
    }
}
