package main.example.hisba_main.productpricehistory.mapper;

import main.example.hisba_main.product.entity.Product;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryCreateRequest;
import main.example.hisba_main.productpricehistory.entity.Availability;
import main.example.hisba_main.productpricehistory.entity.ProductPriceHistory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Locale;

@Component
public class ProductPriceHistoryMapper {

    public ProductPriceHistory toEntity(ProductPriceHistoryCreateRequest dto, Product product, Instant scrapedAt) {
        ProductPriceHistory history = new ProductPriceHistory();
        history.setProduct(product);
        history.setAmount(dto.getAmount());
        history.setOldAmount(dto.getOldAmount());
        history.setDiscountPercent(dto.getDiscountPercent());
        history.setCurrency(dto.getCurrency());
        history.setAvailability(toAvailability(dto.getAvailability()));
        history.setScrapedAt(scrapedAt);
        return history;
    }

    public Availability toAvailability(String raw) {
        if (raw == null) {
            return Availability.UNKNOWN;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s\\-]+", "_");
        return switch (normalized) {
            case "in_stock", "instock", "available" -> Availability.IN_STOCK;
            case "out_of_stock", "outofstock", "unavailable", "sold_out" -> Availability.OUT_OF_STOCK;
            case "pre_order", "preorder" -> Availability.PRE_ORDER;
            default -> Availability.UNKNOWN;
        };
    }
}
