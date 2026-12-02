package main.example.hisba_main.fakediscount.dto;

import main.example.hisba_main.productpricehistory.dto.PromotionDetailsResponse;
import main.example.hisba_main.user.dto.UserResponse;

import java.time.Instant;
import java.util.UUID;

public record WarningPromotionMessage(
        int schemaVersion,
        UUID messageId,
        Instant sentAt,
        UserResponse sentBy,
        FakeDiscountResponse fakeDiscount,
        PromotionDetailsResponse promotion
) {

    public static final int SCHEMA_VERSION = 1;
}
