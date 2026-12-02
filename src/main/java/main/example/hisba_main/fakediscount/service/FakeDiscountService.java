package main.example.hisba_main.fakediscount.service;

import main.example.hisba_main.fakediscount.dto.FakeDiscountCreateRequest;
import main.example.hisba_main.fakediscount.dto.FakeDiscountFilter;
import main.example.hisba_main.fakediscount.dto.FakeDiscountPageResponse;
import main.example.hisba_main.fakediscount.dto.FakeDiscountResponse;
import main.example.hisba_main.fakediscount.dto.WarningSentResponse;

import java.util.UUID;

public interface FakeDiscountService {

    boolean checkLatestPromotion(UUID siteId, UUID productId);

    int scanAll();

    boolean record(UUID siteId, UUID productId, FakeDiscountCreateRequest request);

    FakeDiscountPageResponse findAll(FakeDiscountFilter filter);

    FakeDiscountResponse getById(UUID fakeDiscountId);

    FakeDiscountResponse markReviewed(UUID fakeDiscountId, UUID reviewerId, String note);

    WarningSentResponse sendWarning(UUID fakeDiscountId, UUID senderId);
}
