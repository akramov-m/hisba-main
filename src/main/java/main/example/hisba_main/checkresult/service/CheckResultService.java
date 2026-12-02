package main.example.hisba_main.checkresult.service;

import main.example.hisba_main.checkresult.dto.CheckResultCreateRequest;
import main.example.hisba_main.checkresult.dto.CheckResultResponse;

import java.util.List;
import java.util.UUID;

public interface CheckResultService {

    CheckResultResponse create(CheckResultCreateRequest request);

    CheckResultResponse getById(UUID id);

    List<CheckResultResponse> search(String verdict, UUID productId, String siteCode, int page, int size);
}
