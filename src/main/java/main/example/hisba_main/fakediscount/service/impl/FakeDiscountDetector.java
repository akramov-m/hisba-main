package main.example.hisba_main.fakediscount.service.impl;

import lombok.RequiredArgsConstructor;
import main.example.hisba_main.fakediscount.config.FakeDiscountProperties;
import main.example.hisba_main.fakediscount.dto.FakeDiscountCreateRequest;
import main.example.hisba_main.productpricehistory.dto.PriceObservation;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class FakeDiscountDetector {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final FakeDiscountProperties properties;

    public List<FakeDiscountCreateRequest> detectAll(List<PriceObservation> rows) {
        List<FakeDiscountCreateRequest> findings = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            if (isPromotionStart(rows, i)) {
                evaluate(rows, i).ifPresent(findings::add);
            }
        }
        return findings;
    }

    public Optional<FakeDiscountCreateRequest> detectLatest(List<PriceObservation> rows) {
        int last = rows.size() - 1;
        if (last < 0 || !isPromotionStart(rows, last)) {
            return Optional.empty();
        }
        return evaluate(rows, last);
    }

    static boolean isPromotionStart(List<PriceObservation> rows, int index) {
        return rows.get(index).onSale() && (index == 0 || !rows.get(index - 1).onSale());
    }

    private Optional<FakeDiscountCreateRequest> evaluate(List<PriceObservation> rows, int start) {
        PriceObservation promotion = rows.get(start);
        Instant windowFrom = promotion.scrapedAt().minus(Duration.ofDays(properties.windowDays()));
        List<PriceObservation> window = rows.subList(0, start).stream()
                .filter(row -> !row.scrapedAt().isBefore(windowFrom))
                .filter(PriceObservation::inStock)
                .filter(row -> row.currency().equals(promotion.currency()))
                .toList();
        if (window.size() < properties.minObservations()) {
            return Optional.empty();
        }

        BigDecimal lowest = window.stream().map(PriceObservation::amount).min(Comparator.naturalOrder()).orElseThrow();
        BigDecimal highest = window.stream().map(PriceObservation::amount).max(Comparator.naturalOrder()).orElseThrow();
        BigDecimal claimedOldAmount = claimedOldAmount(promotion);

        Raise raise = largestRaise(window);
        boolean priceRaised = raise != null
                && raise.percent().compareTo(properties.minRaisePercent()) >= 0
                && promotion.amount().compareTo(lowered(raise.low(), properties.returnTolerancePercent())) >= 0;
        boolean inflatedOldPrice = claimedOldAmount != null
                && claimedOldAmount.compareTo(raised(highest, properties.oldPriceTolerancePercent())) > 0;
        if (!priceRaised && !inflatedOldPrice) {
            return Optional.empty();
        }

        Raise evidence = priceRaised ? raise : null;
        return Optional.of(new FakeDiscountCreateRequest(promotion.id(), priceRaised, inflatedOldPrice,
                promotion.scrapedAt(), promotion.amount(), claimedOldAmount, promotion.effectiveDiscountPercent(),
                percentChange(lowest, promotion.amount()), lowest, highest,
                evidence == null ? null : evidence.low(), evidence == null ? null : evidence.peak(),
                evidence == null ? null : evidence.percent(), evidence == null ? null : evidence.peakAt(),
                window.size(), promotion.currency()));
    }

    static BigDecimal claimedOldAmount(PriceObservation row) {
        if (row.oldAmount() != null && row.oldAmount().compareTo(row.amount()) > 0) {
            return row.oldAmount();
        }
        BigDecimal discount = row.discountPercent();
        if (discount != null && discount.signum() > 0 && discount.compareTo(HUNDRED) < 0) {
            return row.amount().multiply(HUNDRED).divide(HUNDRED.subtract(discount), 2, RoundingMode.HALF_UP);
        }
        return null;
    }

    static Raise largestRaise(List<PriceObservation> window) {
        BigDecimal low = null;
        Raise best = null;
        for (PriceObservation row : window) {
            if (low == null || row.amount().compareTo(low) < 0) {
                low = row.amount();
                continue;
            }
            BigDecimal percent = percentChange(low, row.amount()).negate();
            if (percent.signum() > 0 && (best == null || percent.compareTo(best.percent()) > 0)) {
                best = new Raise(low, row.amount(), percent, row.scrapedAt());
            }
        }
        return best;
    }

    private static BigDecimal percentChange(BigDecimal base, BigDecimal value) {
        return base.subtract(value).multiply(HUNDRED).divide(base, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal lowered(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(HUNDRED.subtract(percent)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal raised(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(HUNDRED.add(percent)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    record Raise(BigDecimal low, BigDecimal peak, BigDecimal percent, Instant peakAt) {
    }
}
