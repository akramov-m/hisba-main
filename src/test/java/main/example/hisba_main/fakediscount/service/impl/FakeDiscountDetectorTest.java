package main.example.hisba_main.fakediscount.service.impl;

import main.example.hisba_main.fakediscount.config.FakeDiscountProperties;
import main.example.hisba_main.productpricehistory.dto.PriceObservation;
import main.example.hisba_main.productpricehistory.entity.Availability;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FakeDiscountDetectorTest {

    private static final Instant START = Instant.parse("2026-12-01T07:40:00Z");

    private final FakeDiscountDetector detector = new FakeDiscountDetector(new FakeDiscountProperties(30, 7,
            new BigDecimal("5"), new BigDecimal("1"), new BigDecimal("5"), true, null));

    @Test
    void priceRaisedThenDiscountedBackToTheOldPrice_isFlagged() {
        List<PriceObservation> rows = regular(30, 11, "1000000");
        rows.addAll(regular(10, 1, "1500000"));
        rows.add(row(0, "1000000", "1500000", null, Availability.IN_STOCK));

        assertThat(detector.detectLatest(rows)).hasValueSatisfying(finding -> {
            assertThat(finding.priceRaisedBeforeDiscount()).isTrue();
            assertThat(finding.inflatedOldPrice()).isFalse();
            assertThat(finding.promotionId()).isEqualTo(rows.getLast().id());
            assertThat(finding.priceBeforeRaise()).isEqualByComparingTo("1000000");
            assertThat(finding.raisedPrice()).isEqualByComparingTo("1500000");
            assertThat(finding.raisePercent()).isEqualByComparingTo("50.00");
            assertThat(finding.claimedDiscountPercent()).isEqualByComparingTo("33.33");
            assertThat(finding.realDiscountPercent()).isEqualByComparingTo("0.00");
            assertThat(finding.lowestPriceBefore()).isEqualByComparingTo("1000000");
        });
    }

    @Test
    void oldPriceNeverChargedBefore_isFlagged() {
        List<PriceObservation> rows = regular(30, 1, "3900000");
        rows.add(row(0, "3859000", "8000000", null, Availability.IN_STOCK));

        assertThat(detector.detectLatest(rows)).hasValueSatisfying(finding -> {
            assertThat(finding.inflatedOldPrice()).isTrue();
            assertThat(finding.priceRaisedBeforeDiscount()).isFalse();
            assertThat(finding.claimedOldAmount()).isEqualByComparingTo("8000000");
            assertThat(finding.highestPriceBefore()).isEqualByComparingTo("3900000");
            assertThat(finding.raisedPrice()).isNull();
        });
    }

    @Test
    void impliedOldPriceFromPercentOnly_isChecked() {
        List<PriceObservation> rows = regular(10, 1, "1000000");
        rows.add(row(0, "900000", null, "50", Availability.IN_STOCK));

        assertThat(detector.detectLatest(rows)).hasValueSatisfying(finding -> {
            assertThat(finding.inflatedOldPrice()).isTrue();
            assertThat(finding.claimedOldAmount()).isEqualByComparingTo("1800000.00");
        });
    }

    @Test
    void bothRulesOnOnePromotion_giveOneFinding() {
        List<PriceObservation> rows = regular(30, 11, "1000000");
        rows.addAll(regular(10, 1, "1500000"));
        rows.add(row(0, "1000000", "3000000", null, Availability.IN_STOCK));

        assertThat(detector.detectAll(rows)).singleElement().satisfies(finding -> {
            assertThat(finding.priceRaisedBeforeDiscount()).isTrue();
            assertThat(finding.inflatedOldPrice()).isTrue();
            assertThat(finding.raisedPrice()).isEqualByComparingTo("1500000");
        });
    }

    @Test
    void honestDiscount_isNotFlagged() {
        List<PriceObservation> rows = regular(30, 1, "1000000");
        rows.add(row(0, "800000", "1000000", null, Availability.IN_STOCK));

        assertThat(detector.detectLatest(rows)).isEmpty();
    }

    @Test
    void tooFewObservationsOrOutOfStockRows_areNotEnoughEvidence() {
        List<PriceObservation> rows = regular(6, 1, "1000000");
        rows.add(row(0, "1000000", "3000000", null, Availability.IN_STOCK));
        assertThat(detector.detectLatest(rows)).isEmpty();

        List<PriceObservation> outOfStock = new ArrayList<>();
        for (int day = 30; day >= 1; day--) {
            outOfStock.add(row(day, "1000000", null, null, Availability.OUT_OF_STOCK));
        }
        outOfStock.add(row(0, "1000000", "3000000", null, Availability.IN_STOCK));
        assertThat(detector.detectLatest(outOfStock)).isEmpty();
    }

    @Test
    void onlyTheStartOfAPromotionIsEvaluated() {
        List<PriceObservation> rows = regular(30, 2, "3900000");
        rows.add(row(1, "3859000", "8000000", null, Availability.IN_STOCK));
        rows.add(row(0, "3859000", "8000000", null, Availability.IN_STOCK));

        assertThat(detector.detectLatest(rows)).isEmpty();
        assertThat(detector.detectAll(rows)).singleElement()
                .satisfies(finding -> assertThat(finding.promotionId()).isEqualTo(rows.get(rows.size() - 2).id()));
    }

    private static List<PriceObservation> regular(int fromDaysBefore, int toDaysBefore, String amount) {
        List<PriceObservation> rows = new ArrayList<>();
        for (int day = fromDaysBefore; day >= toDaysBefore; day--) {
            rows.add(row(day, amount, null, null, Availability.IN_STOCK));
        }
        return rows;
    }

    private static PriceObservation row(int daysBefore, String amount, String oldAmount, String discount,
                                        Availability availability) {
        return new PriceObservation(UUID.randomUUID(), START.minus(Duration.ofDays(daysBefore)),
                new BigDecimal(amount), oldAmount == null ? null : new BigDecimal(oldAmount),
                discount == null ? null : new BigDecimal(discount), "UZS", availability);
    }
}
