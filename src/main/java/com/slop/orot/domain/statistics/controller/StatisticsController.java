package com.slop.orot.domain.statistics.controller;

import com.slop.orot.domain.statistics.dto.StatisticsHistoryRequest;
import com.slop.orot.domain.statistics.dto.StatisticsHistoryResponse;
import com.slop.orot.domain.statistics.dto.StatisticsResponse;
import com.slop.orot.domain.statistics.service.StatisticsQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsQueryService queryService;

    @GetMapping
    public ResponseEntity<StatisticsResponse> getCurrent(@AuthenticationPrincipal Long memberId) {
        return ResponseEntity.ok(queryService.getCurrent(memberId));
    }

    @GetMapping("/history")
    public ResponseEntity<StatisticsHistoryResponse> getHistory(
            @AuthenticationPrincipal Long memberId, @Valid @ModelAttribute StatisticsHistoryRequest request) {
        return ResponseEntity.ok(queryService.getHistory(memberId, request.period()));
    }
}
