package main.example.hisba_main.checkresult.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.checkresult.dto.CheckResultCreateRequest;
import main.example.hisba_main.checkresult.dto.CheckResultResponse;
import main.example.hisba_main.checkresult.entity.CheckResult;
import main.example.hisba_main.checkresult.mapper.CheckResultMapper;
import main.example.hisba_main.checkresult.repository.CheckResultRepository;
import main.example.hisba_main.checkresult.service.CheckResultService;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.NotFoundException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CheckResultServiceImpl implements CheckResultService {

    static final int MAX_PAGE_SIZE = 100;
    static final int DEFAULT_PAGE_SIZE = 20;
    private static final Pattern CODE = Pattern.compile("[a-z_]{1,32}");
    private static final Pattern CURRENCY = Pattern.compile("[A-Za-z]{3}");
    private static final Pattern SHA256 = Pattern.compile("[0-9a-fA-F]{64}");

    private final CheckResultRepository checkResultRepository;
    private final CheckResultMapper checkResultMapper;

    @Override
    @Transactional
    public CheckResultResponse create(CheckResultCreateRequest request) {
        validate(request);
        CheckResult result = checkResultMapper.toEntity(request);

        try {
            CheckResult saved = checkResultRepository.saveAndFlush(result);
            log.info("Check result created: id={}, verdict={}, source={}, productId={}",
                    saved.getId(), saved.getVerdict(), saved.getSource(), saved.getProductId());
            return checkResultMapper.toResponse(saved);
        } catch (RuntimeException e) {
            log.error("Failed to create check result: verdict={}, source={}, productId={}",
                    request.verdict(), request.source(), request.productId(), e);
            throw e;
        }
    }

    @Override
    public CheckResultResponse getById(UUID id) {
        return checkResultRepository.findById(id)
                .map(checkResultMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Check result not found: " + id));
    }

    @Override
    public List<CheckResultResponse> search(String verdict, UUID productId, String siteCode, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be >= 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        return checkResultRepository
                .search(blankToNull(verdict, true), productId, blankToNull(siteCode, false), PageRequest.of(page, size))
                .stream()
                .map(checkResultMapper::toResponse)
                .toList();
    }

    private static void validate(CheckResultCreateRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        requireCode("source", request.source());
        requireCode("verdict", request.verdict());
        if (request.checkedAt() == null) {
            throw new BadRequestException("checkedAt is required");
        }
        if (request.currency() != null && !request.currency().isBlank()
                && !CURRENCY.matcher(request.currency().trim()).matches()) {
            throw new BadRequestException("currency must be a 3-letter ISO 4217 code");
        }
        if (request.imageSha256() != null && !request.imageSha256().isBlank()
                && !SHA256.matcher(request.imageSha256().trim()).matches()) {
            throw new BadRequestException("imageSha256 must be 64 hex characters");
        }
        if (request.siteCode() != null && request.siteCode().trim().length() > 64) {
            throw new BadRequestException("siteCode is too long");
        }
    }

    private static void requireCode(String field, String value) {
        if (value == null || !CODE.matcher(value.trim().toLowerCase(Locale.ROOT)).matches()) {
            throw new BadRequestException(field + " is required and must be a lower-case code like 'insufficient_data'");
        }
    }

    private static String blankToNull(String value, boolean lowerCase) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return lowerCase ? value.trim().toLowerCase(Locale.ROOT) : value.trim();
    }
}
