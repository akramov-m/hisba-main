package main.example.hisba_main.fakediscount.dto;

import main.example.hisba_main.fakediscount.entity.FakeDiscountStatus;
import main.example.hisba_main.fakediscount.entity.FakeDiscountType;

import java.util.UUID;

public record FakeDiscountFilter(
        FakeDiscountStatus status,
        UUID siteId,
        FakeDiscountType type,
        int page,
        int size
) {
}
