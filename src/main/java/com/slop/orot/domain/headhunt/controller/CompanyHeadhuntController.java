package com.slop.orot.domain.headhunt.controller;

import com.slop.orot.domain.headhunt.dto.HeadhuntPageResponse;
import com.slop.orot.domain.headhunt.dto.OfferListRequest;
import com.slop.orot.domain.headhunt.dto.OfferSendRequest;
import com.slop.orot.domain.headhunt.dto.OfferSendResponse;
import com.slop.orot.domain.headhunt.dto.OfferStatusRequest;
import com.slop.orot.domain.headhunt.dto.SentOfferListResponse;
import com.slop.orot.domain.headhunt.dto.SentOfferResponse;
import com.slop.orot.domain.headhunt.dto.TalentDetailResponse;
import com.slop.orot.domain.headhunt.dto.TalentListRequest;
import com.slop.orot.domain.headhunt.dto.TalentRecommendationResponse;
import com.slop.orot.domain.headhunt.dto.TalentResponse;
import com.slop.orot.domain.headhunt.dto.TalentSolutionResponse;
import com.slop.orot.domain.headhunt.entity.SolutionType;
import com.slop.orot.domain.headhunt.service.HeadhuntOfferService;
import com.slop.orot.domain.headhunt.service.TalentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/companies/me")
@RequiredArgsConstructor
public class CompanyHeadhuntController {

    private final TalentService talentService;
    private final HeadhuntOfferService offerService;

    /**
     * [HEAD-002] 인재 목록 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 분야, 닉네임, 정렬, 페이지 번호와 크기
     * @return 인재 한 페이지
     * */
    @GetMapping("/talents")
    public ResponseEntity<HeadhuntPageResponse<TalentResponse>> getTalents(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute TalentListRequest request) {
        return ResponseEntity.ok(talentService.getTalents(memberId, request));
    }

    /**
     * [HEAD-008] 추천 인재 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param fieldId 추천받을 분야, 없으면 우리 기업이 가장 많이 낸 분야
     * @return 추천한 분야와 인재 최대 3명
     * */
    @GetMapping("/talents/recommendations")
    public ResponseEntity<TalentRecommendationResponse> getRecommendations(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) Long fieldId) {
        return ResponseEntity.ok(talentService.getRecommendations(memberId, fieldId));
    }

    /**
     * [HEAD-003] 인재 상세 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param userId 인재 ID
     * @return 통과한 풀이 목록과 우리 기업이 보낸 제안
     * */
    @GetMapping("/talents/{userId}")
    public ResponseEntity<TalentDetailResponse> getTalent(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long userId) {
        return ResponseEntity.ok(talentService.getTalent(memberId, userId));
    }

    /**
     * [HEAD-003] 인재 풀이 상세 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param userId 인재 ID
     * @param solutionType 풀이 종류
     * @param solutionId 풀이 ID
     * @return 문제, 연락처를 가린 답안, 채점 결과
     * */
    @GetMapping("/talents/{userId}/solutions/{solutionType}/{solutionId}")
    public ResponseEntity<TalentSolutionResponse> getSolution(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long userId,
            @PathVariable SolutionType solutionType,
            @PathVariable Long solutionId) {
        return ResponseEntity.ok(talentService.getSolution(memberId, userId, solutionType, solutionId));
    }

    /**
     * [HEAD-004] 제안 보내기 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 인재, 포지션 이름, 분야, 고용 형태, 근무지, 메시지
     * @return 201과 보낸 제안
     * */
    @PostMapping("/headhunt-offers")
    public ResponseEntity<OfferSendResponse> sendOffer(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody OfferSendRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(offerService.send(memberId, request));
    }

    /**
     * [HEAD-005] 보낸 제안 목록 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request 상태, 페이지 번호와 크기
     * @return 상태별 개수와 제안 한 페이지
     * */
    @GetMapping("/headhunt-offers")
    public ResponseEntity<SentOfferListResponse> getSentOffers(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute OfferListRequest request) {
        return ResponseEntity.ok(offerService.getSentOffers(memberId, request));
    }

    /**
     * [HEAD-009] 제안 취소 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param offerId 제안 ID
     * @param request CANCELED
     * @return 취소한 제안
     * */
    @PatchMapping("/headhunt-offers/{offerId}")
    public ResponseEntity<SentOfferResponse> cancelOffer(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long offerId,
            @Valid @RequestBody OfferStatusRequest request) {
        return ResponseEntity.ok(offerService.cancel(memberId, offerId, request.status()));
    }
}
