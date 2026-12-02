package main.example.hisba_main.ingestion.service.impl;

import main.example.hisba_main.ingestion.dto.CrawlerProductMessage;
import main.example.hisba_main.productpricehistory.dto.ProductPriceHistoryCreateRequest;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;

import static main.example.hisba_main.ingestion.service.impl.CrawlerProductIngestionServiceImpl.validatePrice;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CrawlerPriceValidationTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private static ProductPriceHistoryCreateRequest price(String amount, String oldAmount, String discount, String currency) {
        ProductPriceHistoryCreateRequest price = new ProductPriceHistoryCreateRequest();
        price.setAmount(amount != null ? new BigDecimal(amount) : null);
        price.setOldAmount(oldAmount != null ? new BigDecimal(oldAmount) : null);
        price.setDiscountPercent(discount != null ? new BigDecimal(discount) : null);
        price.setCurrency(currency);
        price.setAvailability("in_stock");
        return price;
    }

    private static ProductPriceHistoryCreateRequest price(String amount) {
        return price(amount, null, null, "UZS");
    }

    @Test
    void parsesCrawlerMessagePricesExactly() {
        String json = """
                {"schemaVersion":1,"scrapedAt":"2026-11-26T22:00:00Z",
                 "site":{"code":"openshop","name":"OpenShop","url":"https://openshop.uz/"},
                 "product":{"externalId":"111799","name":"Zalman Z10 DS"},
                 "price":{"amount":"1126000","oldAmount":"2616000","discountPercent":"56.96",
                          "currency":"UZS","availability":"in_stock"}}
                """;

        ProductPriceHistoryCreateRequest price = jsonMapper.readValue(json, CrawlerProductMessage.class).price();

        assertThat(price.getAmount()).isEqualByComparingTo("1126000");
        assertThat(price.getOldAmount()).isEqualByComparingTo("2616000");
        assertThat(price.getDiscountPercent()).isEqualByComparingTo("56.96");
        assertThat(validatePrice(price)).isNull();
    }

    @Test
    void jsonNumbersAreParsedWithoutFloatingPointLoss() {
        String json = """
                {"amount": 99999999999999999.99, "currency": "UZS"}
                """;

        ProductPriceHistoryCreateRequest price = jsonMapper.readValue(json, ProductPriceHistoryCreateRequest.class);

        assertThat(price.getAmount()).isEqualTo(new BigDecimal("99999999999999999.99"));
        assertThat(validatePrice(price)).isNull();
    }

    @Test
    void acceptsValidAmounts() {
        assertThat(validatePrice(price("1126000"))).isNull();
        assertThat(validatePrice(price("1126000.00"))).isNull();
        assertThat(validatePrice(price("1126000.50"))).isNull();
        assertThat(validatePrice(null)).isNull();
    }

    @Test
    void rejectsAmountsThatDatabaseWouldRound() {
        assertThat(validatePrice(price("1126000.555"))).contains("decimal places");
    }

    @Test
    void rejectsAmountsTooLargeForColumn() {
        assertThat(validatePrice(price("100000000000000000"))).contains("too large");
    }

    @Test
    void rejectsZeroNegativeAndMissingAmounts() {
        assertThat(validatePrice(price("0"))).contains("greater than 0");
        assertThat(validatePrice(price("-5"))).contains("greater than 0");
        assertThat(validatePrice(price(null))).contains("missing");
    }

    @Test
    void rejectsInvalidCurrencyAndDiscount() {
        assertThat(validatePrice(price("10", null, null, "sum"))).contains("currency");
        assertThat(validatePrice(price("10", null, null, null))).contains("currency");
        assertThat(validatePrice(price("10", null, "101", "UZS"))).contains("discountPercent");
    }

    @Test
    void formattedAmountsAreRejectedAtParseTimeNotMisread() {
        String json = """
                {"amount": "1 126 000", "currency": "UZS"}
                """;
        assertThatThrownBy(() -> jsonMapper.readValue(json, ProductPriceHistoryCreateRequest.class))
                .isInstanceOf(JacksonException.class);
    }
}
