package com.slop.orot.domain.admin.service;

import com.slop.orot.domain.admin.dto.AdminMemberListRequest;
import com.slop.orot.domain.admin.dto.AdminMemberListResponse;
import com.slop.orot.domain.admin.dto.AdminMemberResponse;
import com.slop.orot.domain.admin.dto.AdminMemberStatusRequest;
import com.slop.orot.domain.auth.repository.RefreshTokenRepository;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Locale;

/**
 * 관리자의 회원 관리 기능
 * 접근 권한은 SecurityConfig가 /api/admin/**를 ADMIN에게만 열어 막는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminMemberService {

    private static final int DEFAULT_PAGE_SIZE = 20;

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    /**
     * 회원 목록을 가입 시각 최신순으로 돌려준다. 관리자 계정은 포함하지 않는다.
     * 상태를 지정하지 않으면 탈퇴 계정은 포함하지 않는다.
     *
     * @param request 조회 조건
     * @return 회원 목록과 페이지 정보
     * @throws BusinessException INVALID_INPUT: 관리자 유형을 요청했을 때
     */
    @Transactional(readOnly = true)
    public AdminMemberListResponse getMembers(AdminMemberListRequest request) {
        int page = request.page() == null ? 1 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        // DB는 페이지를 0부터 세므로 1을 뺀다. 가입 시각이 같으면 ID로 순서를 고정한다.
        Pageable pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Direction.DESC, "createdAt", "memberId"));

        Page<Member> members = search(request, pageable);

        return new AdminMemberListResponse(
                members.map(AdminMemberResponse::from).getContent(),
                page,
                size,
                members.getTotalElements(),
                members.getTotalPages());
    }

    /**
     * 조회 조건을 DB 검색 값으로 바꿔 조회한다.
     *
     * @param request  조회 조건
     * @param pageable 페이지와 정렬
     * @return 조건에 맞는 회원. 검색어에 숫자가 아닌 글자가 있으면 빈 결과
     * @throws BusinessException INVALID_INPUT: 관리자 유형을 요청했을 때
     */
    private Page<Member> search(AdminMemberListRequest request, Pageable pageable) {
        if (request.role() == Role.ADMIN) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        List<Role> roles = request.role() == null
                ? List.of(Role.USER, Role.COMPANY)
                : List.of(request.role());
        // 탈퇴 계정은 상태를 INACTIVE로 지정했을 때만 보여 준다.
        List<MemberStatus> statuses = request.status() == null
                ? List.of(MemberStatus.ACTIVE, MemberStatus.SUSPENDED)
                : List.of(request.status());

        return memberRepository.search(roles, statuses, toLikePattern(request.keyword()), pageable);
    }

    /**
     * 검색어를 소문자 LIKE 패턴으로 바꾼다.
     *
     * @param keyword 검색어
     * @return LIKE 패턴. 검색어가 없으면 모든 값에 맞는 "%"
     */
    private String toLikePattern(String keyword) {
        if (keyword == null) return "%";

        // %, _ 를 글자 그대로 찾도록 ! 를 붙인다.
        String escaped = keyword.strip().replaceFirst("^#", "")
                .toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");

        return "%" + escaped + "%";
    }

    /**
     * 회원을 비활성화하거나 다시 활성화한다. 두 경우 모두 Refresh Token을 지운다.
     *
     * @param memberId 대상 회원 ID
     * @param request  바꿀 상태와 사유
     * @return 변경된 회원
     * @throws BusinessException MEMBER_NOT_FOUND: 회원이 없을 때,
     *                           ADMIN_TARGET_FORBIDDEN: 관리자 계정일 때,
     *                           WITHDRAWN_MEMBER: 탈퇴한 계정일 때,
     *                           ALREADY_PROCESSED: 이미 같은 상태일 때
     */
    @Transactional
    public AdminMemberResponse changeStatus(Long memberId, AdminMemberStatusRequest request) {
        Member member = memberRepository.findByIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));

        // 본인도 관리자 계정이므로 여기서 함께 막힌다.
        if (member.getRole() == Role.ADMIN) {
            throw new BusinessException(ErrorCode.ADMIN_TARGET_FORBIDDEN);
        }
        if (member.getStatus() == MemberStatus.INACTIVE) {
            throw new BusinessException(ErrorCode.WITHDRAWN_MEMBER);
        }
        if (member.getStatus() == request.status()) {
            throw new BusinessException(ErrorCode.ALREADY_PROCESSED);
        }

        if (request.status() == MemberStatus.SUSPENDED) {
            member.suspend();
            // 확정된 뒤에 지운다. 삭제에 실패해도 재발급은 상태 검사로 막힌다.
            deleteRefreshTokenAfterCommit(memberId);
        } else {
            // 활성화 전에 지운다. 삭제에 실패하면 예외가 나서 계정이 비활성 상태로 남는다.
            refreshTokenRepository.delete(memberId);
            member.activate();
        }

        return AdminMemberResponse.from(member);
    }

    /**
     * DB 저장이 확정된 뒤에 Refresh Token을 지운다.
     * 삭제에 실패해도 비활성 회원의 재발급은 상태 검사로 막히므로 요청은 성공으로 둔다.
     *
     * @param memberId 회원 ID
     */
    private void deleteRefreshTokenAfterCommit(Long memberId) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            refreshTokenRepository.delete(memberId);
                        } catch (RuntimeException e) {
                            log.warn("Refresh Token 삭제 실패: memberId={}, {}",
                                    memberId, e.getClass().getSimpleName());
                        }
                    }
                }
        );
    }
}