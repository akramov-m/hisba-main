package main.example.hisba_main.checkresult.service.impl;

import main.example.hisba_main.checkresult.dto.CheckResultCreateRequest;
import main.example.hisba_main.checkresult.dto.CheckResultResponse;
import main.example.hisba_main.checkresult.entity.CheckResult;
import main.example.hisba_main.checkresult.mapper.CheckResultMapper;
import main.example.hisba_main.checkresult.repository.CheckResultRepository;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CheckResultServiceImplTest {

    private static final String PAYLOAD = """
            {"source":"photo","verdict":"violation","siteCode":"idea",
             "productId":"0193a000-0000-7000-8000-000000000001","currency":"usd",
             "claim":{"siteCode":"idea","brand":"Samsung","oldPrice":"39.99","newPrice":"29.99",
                      "discountPercent":null,"currency":"USD","source":"photo"},
             "analysis":{"promotionStart":"2026-11-01T22:00:00Z","promotionStartObserved":true,
                         "referencePrice":"24.99","realDiscountPercent":"0.00"},
             "rules":[{"code":"lowest_price_30d","status":"failed","critical":true,
                       "facts":{"reference_price":"24.99"}}],
             "extraction":{"model":"gemini-3.5-flash-lite","promptVersion":"extract_promotion_v2","confidence":0.9},
             "needsReview":false,
             "imageSha256":"ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789",
             "checkedAt":"2026-12-02T07:00:00Z","someFutureField":1}""";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private CheckResultRepository repository;
    private CheckResultServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(CheckResultRepository.class);
        service = new CheckResultServiceImpl(repository, new CheckResultMapper());
        when(repository.saveAndFlush(any(CheckResult.class))).thenAnswer(call -> call.getArgument(0));
    }

    private CheckResultCreateRequest request(String json) {
        return jsonMapper.readValue(json, CheckResultCreateRequest.class);
    }

    @Test
    void create_storesTheContractFaithfully() {
        CheckResultResponse response = service.create(request(PAYLOAD));

        ArgumentCaptor<CheckResult> saved = ArgumentCaptor.forClass(CheckResult.class);
        verify(repository).saveAndFlush(saved.capture());
        CheckResult stored = saved.getValue();
        assertThat(stored.getVerdict()).isEqualTo("violation");
        assertThat(stored.getCurrency()).isEqualTo("USD");
        assertThat(stored.getImageSha256()).isEqualTo(
                "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789");
        assertThat(stored.getCheckedAt()).isEqualTo(Instant.parse("2026-12-02T07:00:00Z"));
        assertThat(stored.getClaim()).containsEntry("newPrice", "29.99");
        assertThat(stored.getRules()).hasSize(1);
        assertThat(response.analysis()).containsEntry("referencePrice", "24.99");
    }

    @Test
    void create_acceptsAnUnresolvedCheckWithoutOptionalParts() {
        CheckResultResponse response = service.create(request("""
                {"source":"manual","verdict":"product_not_found","checkedAt":"2026-12-02T07:00:00Z"}"""));

        assertThat(response.productId()).isNull();
        assertThat(response.needsReview()).isFalse();
    }

    @Test
    void create_rejectsInvalidInputWithoutSaving() {
        List<String> bad = List.of(
                PAYLOAD.replace("\"source\":\"photo\"", "\"source\":\"\""),
                PAYLOAD.replace("\"verdict\":\"violation\"", "\"verdict\":\"Not A Code!\""),
                PAYLOAD.replace("\"checkedAt\":\"2026-12-02T07:00:00Z\"", "\"checkedAt\":null"),
                PAYLOAD.replace("\"currency\":\"usd\"", "\"currency\":\"dollars\""),
                PAYLOAD.replace("ABCDEF0123456789", "nothex"));

        for (String json : bad) {
            assertThatThrownBy(() -> service.create(request(json))).isInstanceOf(BadRequestException.class);
        }
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void getById_unknownIs404() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(id)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void search_normalizesFiltersAndLimitsPaging() {
        when(repository.search(any(), any(), any(), any())).thenReturn(List.of());

        service.search(" Violation ", null, " ", 2, 50);

        verify(repository).search(eq("violation"), eq(null), eq(null), eq(PageRequest.of(2, 50)));
        assertThatThrownBy(() -> service.search(null, null, null, 0, 101)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.search(null, null, null, -1, 10)).isInstanceOf(BadRequestException.class);
    }
}
