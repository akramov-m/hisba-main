package main.example.hisba_main.productpricehistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import java.math.BigDecimal;
import java.time.Instant;

@JsonFormat(shape = JsonFormat.Shape.ARRAY)
@JsonPropertyOrder({"at", "amount"})
public record ProductPriceHistoryPoint(
        Instant at,
        BigDecimal amount
) {
}
