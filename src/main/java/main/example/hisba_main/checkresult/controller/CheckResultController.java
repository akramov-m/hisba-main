package main.example.hisba_main.checkresult.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import main.example.hisba_main.checkresult.dto.CheckResultCreateRequest;
import main.example.hisba_main.checkresult.dto.CheckResultResponse;
import main.example.hisba_main.checkresult.service.CheckResultService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Check results", description = "Discount checks done by hisba-ai (audit trail and review queue)")
@RestController
@RequestMapping("/api/check-results")
@RequiredArgsConstructor
public class CheckResultController {

    private final CheckResultService checkResultService;

    @Operation(summary = "Store one finished discount check (sent by hisba-ai)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CheckResultResponse create(@RequestBody CheckResultCreateRequest request) {
        return checkResultService.create(request);
    }

    @Operation(summary = "Get one stored check result")
    @GetMapping("/{id}")
    public CheckResultResponse getById(@PathVariable UUID id) {
        return checkResultService.getById(id);
    }

    @Operation(summary = "List stored check results, newest first, optionally filtered")
    @GetMapping
    public List<CheckResultResponse> search(@RequestParam(required = false) String verdict,
                                            @RequestParam(required = false) UUID productId,
                                            @RequestParam(required = false) String siteCode,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return checkResultService.search(verdict, productId, siteCode, page, size);
    }
}
