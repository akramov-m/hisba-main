package main.example.hisba_main.fakediscount.dto;

import java.util.List;

public record FakeDiscountPageResponse(
        List<FakeDiscountResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
