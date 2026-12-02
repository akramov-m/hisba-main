package main.example.hisba_main.fakediscount.dto;

import jakarta.validation.constraints.Size;

public record FakeDiscountReviewRequest(
        @Size(max = 2000) String note
) {
}
