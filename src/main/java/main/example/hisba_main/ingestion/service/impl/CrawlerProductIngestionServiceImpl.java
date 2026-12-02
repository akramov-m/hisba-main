package main.example.hisba_main.ingestion.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.brand.service.BrandService;
import main.example.hisba_main.ingestion.dto.CrawlerProductMessage;
import main.example.hisba_main.ingestion.service.CrawlerProductIngestionService;
import main.example.hisba_main.product.dto.ProductCreateRequest;
import main.example.hisba_main.product.service.ProductService;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryCreateRequest;
import main.example.hisba_main.productpricehistory.service.ProductPriceHistoryService;
import main.example.hisba_main.site.service.SiteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CrawlerProductIngestionServiceImpl implements CrawlerProductIngestionService {

    static final int SUPPORTED_SCHEMA_VERSION = 1;
    static final int MONEY_PRECISION = 19;
    static final int MONEY_SCALE = 2;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Z]{3}");

    private final SiteService siteService;
    private final BrandService brandService;
    private final ProductService productService;
    private final ProductPriceHistoryService productPriceHistoryService;

    @Override
    @Transactional
    public void ingest(CrawlerProductMessage message) {
        if (!isValid(message)) {
            return;
        }

        UUID siteId = siteService.findIdByCode(message.site().getCode())
                .orElseGet(() -> siteService.create(message.site()));

        UUID productId = productService.findIdBySiteIdAndExternalId(siteId, message.product().getExternalId())
                .map(existingId -> {
                    productService.update(existingId, resolveBrandId(message.product()), message.product(),
                            message.scrapedAt());
                    return existingId;
                })
                .orElseGet(() -> productService.create(siteId, resolveBrandId(message.product()),
                        message.product(), message.scrapedAt()));

        if (message.price() == null) {
            log.info("No price in message, price history not created: site={}, externalId={}",
                    message.site().getCode(), message.product().getExternalId());
            return;
        }

        productPriceHistoryService.create(productId, message.price(), message.scrapedAt());
    }

    private UUID resolveBrandId(ProductCreateRequest product) {
        String brand = product.getBrand();
        if (isBlank(brand)) {
            return null;
        }
        return brandService.findIdByName(brand)
                .orElseGet(() -> brandService.create(brand, product.getBrandImageUrl()));
    }

    private boolean isValid(CrawlerProductMessage message) {
        if (message == null) {
            log.warn("Skipping empty crawler message");
            return false;
        }
        if (message.schemaVersion() == null || message.schemaVersion() != SUPPORTED_SCHEMA_VERSION) {
            log.warn("Skipping crawler message with unsupported schemaVersion={}", message.schemaVersion());
            return false;
        }
        if (message.site() == null || isBlank(message.site().getCode())
                || message.product() == null || isBlank(message.product().getExternalId())) {
            log.warn("Skipping crawler message without site.code or product.externalId: {}", message);
            return false;
        }
        if (isBlank(message.product().getName())) {
            log.warn("Skipping crawler message without product.name: site={}, externalId={}",
                    message.site().getCode(), message.product().getExternalId());
            return false;
        }
        if (message.scrapedAt() == null) {
            log.warn("Skipping crawler message without scrapedAt: site={}, externalId={}",
                    message.site().getCode(), message.product().getExternalId());
            return false;
        }
        String priceError = validatePrice(message.price());
        if (priceError != null) {
            log.warn("Skipping crawler message with invalid price ({}): site={}, externalId={}, price={}",
                    priceError, message.site().getCode(), message.product().getExternalId(), message.price());
            return false;
        }
        return true;
    }

    static String validatePrice(ProductPriceHistoryCreateRequest price) {
        if (price == null) {
            return null;
        }
        if (price.getAmount() == null) {
            return "amount is missing";
        }
        String amountError = validateMoney("amount", price.getAmount());
        if (amountError != null) {
            return amountError;
        }
        if (price.getOldAmount() != null) {
            String oldAmountError = validateMoney("oldAmount", price.getOldAmount());
            if (oldAmountError != null) {
                return oldAmountError;
            }
        }
        if (price.getDiscountPercent() != null
                && (price.getDiscountPercent().signum() < 0 || price.getDiscountPercent().compareTo(HUNDRED) > 0)) {
            return "discountPercent must be between 0 and 100";
        }
        if (price.getCurrency() == null || !CURRENCY_CODE.matcher(price.getCurrency()).matches()) {
            return "currency must be a 3-letter ISO 4217 code";
        }
        return null;
    }

    private static String validateMoney(String field, BigDecimal value) {
        if (value.signum() <= 0) {
            return field + " must be greater than 0";
        }
        if (value.stripTrailingZeros().scale() > MONEY_SCALE) {
            return field + " has more than " + MONEY_SCALE + " decimal places";
        }
        if (value.precision() - value.scale() > MONEY_PRECISION - MONEY_SCALE) {
            return field + " is too large for numeric(" + MONEY_PRECISION + "," + MONEY_SCALE + ")";
        }
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
