package main.example.hisba_main.productpricehistory.dto;

public record PriceChangeStats(
        long up,
        long down
) {

    public long total() {
        return up + down;
    }
}
