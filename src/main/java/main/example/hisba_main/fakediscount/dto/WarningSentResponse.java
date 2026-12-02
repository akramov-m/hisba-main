package main.example.hisba_main.fakediscount.dto;

import java.time.Instant;
import java.util.UUID;

public record WarningSentResponse(
        UUID messageId,
        UUID fakeDiscountId,
        String topic,
        Instant sentAt
) {
}
