package com.slop.orot.domain.headhunt.controller;

import com.slop.orot.domain.headhunt.dto.HeadhuntPageResponse;
import com.slop.orot.domain.headhunt.dto.HeadhuntSettingRequest;
import com.slop.orot.domain.headhunt.dto.HeadhuntSettingResponse;
import com.slop.orot.domain.headhunt.dto.MySolutionListRequest;
import com.slop.orot.domain.headhunt.dto.MySolutionResponse;
import com.slop.orot.domain.headhunt.dto.OfferListRequest;
import com.slop.orot.domain.headhunt.dto.OfferStatusRequest;
import com.slop.orot.domain.headhunt.dto.ReceivedOfferListResponse;
import com.slop.orot.domain.headhunt.dto.ReceivedOfferResponse;
import com.slop.orot.domain.headhunt.entity.SolutionType;
import com.slop.orot.domain.headhunt.service.HeadhuntOfferService;
import com.slop.orot.domain.headhunt.service.HeadhuntSettingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserHeadhuntController {

    private final HeadhuntSettingService settingService;
    private final HeadhuntOfferService offerService;

    /**
     * [HEAD-001] 포지션 제안 설정 조회 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @return 켰는지 여부, 풀이 수, 답변 대기 제안 수
     * */
    @GetMapping("/headhunt")
    public ResponseEntity<HeadhuntSettingResponse> getSetting(@AuthenticationPrincipal Long memberId) {
        return ResponseEntity.ok(settingService.getSetting(memberId));
    }

    /**
     * [HEAD-001] 포지션 제안 받기 켜기·끄기 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 켤지 끌지
     * @return 바뀐 설정
     * */
    @PatchMapping("/headhunt")
    public ResponseEntity<HeadhuntSettingResponse> changeSetting(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody HeadhuntSettingRequest request) {
        return ResponseEntity.ok(settingService.changeSetting(memberId, request.isOpen()));
    }

    /**
     * [HEAD-007] 기업에 보여 줄 내 풀이 목록 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 풀이 종류, 페이지 번호와 크기
     * @return 내 풀이 한 페이지
     * */
    @GetMapping("/headhunt/solutions")
    public ResponseEntity<HeadhuntPageResponse<MySolutionResponse>> getSolutions(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute MySolutionListRequest request) {
        return ResponseEntity.ok(settingService.getSolutions(memberId, request));
    }

    /**
     * [HEAD-007] 풀이 숨기기 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param solutionType 풀이 종류
     * @param solutionId 풀이 ID
     * @return 204, 이미 숨긴 풀이여도 같다
     * */
    @PutMapping("/headhunt/solutions/{solutionType}/{solutionId}/hidden")
    public ResponseEntity<Void> hideSolution(
            @AuthenticationPrincipal Long memberId,
            @PathVariable SolutionType solutionType,
            @PathVariable Long solutionId) {
        settingService.hide(memberId, solutionType, solutionId);
        return ResponseEntity.noContent().build();
    }

    /**
     * [HEAD-007] 풀이 다시 보이기 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param solutionType 풀이 종류
     * @param solutionId 풀이 ID
     * @return 204, 숨기지 않은 풀이여도 같다
     * */
    @DeleteMapping("/headhunt/solutions/{solutionType}/{solutionId}/hidden")
    public ResponseEntity<Void> showSolution(
            @AuthenticationPrincipal Long memberId,
            @PathVariable SolutionType solutionType,
            @PathVariable Long solutionId) {
        settingService.show(memberId, solutionType, solutionId);
        return ResponseEntity.noContent().build();
    }

    /**
     * [HEAD-005] 받은 제안 목록 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 상태, 페이지 번호와 크기
     * @return 상태별 개수와 제안 한 페이지
     * */
    @GetMapping("/headhunt-offers")
    public ResponseEntity<ReceivedOfferListResponse> getReceivedOffers(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute OfferListRequest request) {
        return ResponseEntity.ok(offerService.getReceivedOffers(memberId, request));
    }

    /**
     * [HEAD-005] 받은 제안 상세 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param offerId 제안 ID
     * @return 제안 한 건
     * */
    @GetMapping("/headhunt-offers/{offerId}")
    public ResponseEntity<ReceivedOfferResponse> getReceivedOffer(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long offerId) {
        return ResponseEntity.ok(offerService.getReceivedOffer(memberId, offerId));
    }

    /**
     * [HEAD-010] 제안 수락·거절 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param offerId 제안 ID
     * @param request ACCEPTED나 REJECTED
     * @return 답한 제안
     * */
    @PatchMapping("/headhunt-offers/{offerId}")
    public ResponseEntity<ReceivedOfferResponse> answerOffer(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long offerId,
            @Valid @RequestBody OfferStatusRequest request) {
        return ResponseEntity.ok(offerService.answer(memberId, offerId, request.status()));
    }
}
