package com.slop.orot.domain.user.controller;

import com.slop.orot.domain.user.dto.NicknameCheckRequest;
import com.slop.orot.domain.user.dto.NicknameCheckResponse;
import com.slop.orot.domain.user.dto.SolutionHistoryRequest;
import com.slop.orot.domain.user.dto.SolutionHistoryResponse;
import com.slop.orot.domain.user.dto.UserProfileResponse;
import com.slop.orot.domain.user.dto.UserProfileUpdateRequest;
import com.slop.orot.domain.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * 내 프로필 조회 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @return 이메일과 닉네임
     * */
    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getMyProfile(@AuthenticationPrincipal Long memberId) {
        return ResponseEntity.ok(userService.getMyProfile(memberId));
    }

    /**
     * 닉네임 중복 검사 API
     * 프로필 수정 화면에서 수정 전에 호출한다. (예: GET /api/users/nickname-check?nickname=범수)
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param nicknameCheckRequest 확인할 닉네임
     * @return 사용 가능 여부
     * */
    @GetMapping("/nickname-check")
    public ResponseEntity<NicknameCheckResponse> checkNickname(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute NicknameCheckRequest nicknameCheckRequest) {
        return ResponseEntity.ok(userService.checkNickname(memberId, nicknameCheckRequest.nickname()));
    }

    /**
     * 내 프로필 수정 API
     * 수정할 때도 서버가 중복을 다시 확인해, 이미 쓰는 닉네임이면 409로 거절한다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param userProfileUpdateRequest 새 닉네임이 담긴 수정 요청
     * @return 수정된 프로필
     * */
    @PatchMapping("/me")
    public ResponseEntity<UserProfileResponse> updateMyProfile(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody UserProfileUpdateRequest userProfileUpdateRequest) {
        return ResponseEntity.ok(userService.updateMyProfile(memberId, userProfileUpdateRequest));
    }

    /**
     * [USER-003] 내 문제 풀이 내역 API
     * 실무 풀이와 연습 풀이를 한 목록으로 최신순 조회한다. (예: GET /api/users/me/solutions?type=PRACTICE&page=0&size=20)
     * 항목의 type이 COMPANY면 GET /api/submissions/{submissionId}, PRACTICE면 GET /api/practice/submissions/{submissionId}로 상세를 본다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param solutionHistoryRequest 종류(COMPANY·PRACTICE, 없으면 둘 다), 페이지 번호·크기
     * @return 풀이 내역 한 페이지
     * */
    @GetMapping("/me/solutions")
    public ResponseEntity<SolutionHistoryResponse> getMySolutions(
            @AuthenticationPrincipal Long memberId,
            @Valid @ModelAttribute SolutionHistoryRequest solutionHistoryRequest) {
        return ResponseEntity.ok(userService.getMySolutions(memberId, solutionHistoryRequest));
    }
}
