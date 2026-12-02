package main.example.hisba_main.user.dto;

import java.util.List;

public record UserPageResponse(
        List<UserDetailsResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
