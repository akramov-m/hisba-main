package main.example.hisba_main.fakediscount.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import main.example.hisba_main.common.config.OpenApiConfig;
import main.example.hisba_main.fakediscount.dto.FakeDiscountFilter;
import main.example.hisba_main.fakediscount.dto.FakeDiscountPageResponse;
import main.example.hisba_main.fakediscount.dto.FakeDiscountResponse;
import main.example.hisba_main.fakediscount.dto.FakeDiscountReviewRequest;
import main.example.hisba_main.fakediscount.dto.WarningSentResponse;
import main.example.hisba_main.fakediscount.entity.FakeDiscountStatus;
import main.example.hisba_main.fakediscount.entity.FakeDiscountType;
import main.example.hisba_main.fakediscount.service.FakeDiscountService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Fake discounts", description = "Detected artificial discounts; Competition Committee employees only")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/api/fake-discounts")
@RequiredArgsConstructor
public class FakeDiscountController {

    private final FakeDiscountService fakeDiscountService;

    @Operation(summary = "Detected fake discounts, newest detection first, paged")
    @GetMapping
    public FakeDiscountPageResponse findAll(
            @RequestParam(required = false) FakeDiscountStatus status,
            @RequestParam(required = false) UUID siteId,
            @RequestParam(required = false) FakeDiscountType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return fakeDiscountService.findAll(new FakeDiscountFilter(status, siteId, type, page, size));
    }

    @Operation(summary = "One fake discount case with its evidence")
    @GetMapping("/{id}")
    public FakeDiscountResponse getById(@PathVariable UUID id) {
        return fakeDiscountService.getById(id);
    }

    @Operation(summary = "Mark the case as reviewed by the current employee (after the seller was notified)")
    @PostMapping("/{id}/review")
    public FakeDiscountResponse markReviewed(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody(required = false) FakeDiscountReviewRequest request) {
        return fakeDiscountService.markReviewed(id, UUID.fromString(jwt.getSubject()),
                request == null ? null : request.note());
    }

    @Operation(summary = "Send a warning: publishes the case with all promotion data to Kafka topic warning-promotion")
    @PostMapping("/{id}/warning")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public WarningSentResponse sendWarning(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return fakeDiscountService.sendWarning(id, UUID.fromString(jwt.getSubject()));
    }
}
