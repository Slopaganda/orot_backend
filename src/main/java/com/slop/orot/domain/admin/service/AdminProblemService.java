package com.slop.orot.domain.admin.service;

import com.slop.orot.domain.admin.dto.AdminProblemListRequest;
import com.slop.orot.domain.admin.dto.AdminProblemListResponse;
import com.slop.orot.domain.admin.dto.AdminProblemResponse;
import com.slop.orot.domain.admin.dto.AdminProblemVisibilityRequest;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * 관리자의 문제 관리 기능
 * 접근 권한은 SecurityConfig가 /api/admin/**를 ADMIN에게만 열어 막는다.
 */
@Service
@RequiredArgsConstructor
public class AdminProblemService {

    private static final int DEFAULT_PAGE_SIZE = 20;

    private final ProblemRepository problemRepository;

    /**
     * 게시된 적이 있는 문제 목록을 문제 ID 최신순으로 돌려준다. 임시 저장 문제는 포함하지 않는다.
     *
     * @param request 조회 조건
     * @return 문제 목록과 페이지 정보
     * @throws BusinessException INVALID_INPUT: 임시 저장(DRAFT) 상태를 요청했을 때
     */
    @Transactional(readOnly = true)
    public AdminProblemListResponse getProblems(AdminProblemListRequest request) {
        if (request.status() == ProblemStatus.DRAFT) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        int page = request.page() == null ? 1 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();
        Pageable pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Direction.DESC, "problemId"));

        List<ProblemStatus> statuses = request.status() == null
                ? List.of(ProblemStatus.OPEN, ProblemStatus.CLOSED,
                ProblemStatus.CANCELED, ProblemStatus.HIDDEN)
                : List.of(request.status());

        Page<Problem> problems = problemRepository.searchForAdmin(
                statuses, toLikePattern(request.keyword()), pageable);

        return new AdminProblemListResponse(
                problems.map(AdminProblemResponse::from).getContent(),
                page,
                size,
                problems.getTotalElements(),
                problems.getTotalPages());
    }

    /**
     * 검색어를 소문자 LIKE 패턴으로 바꾼다.
     *
     * @param keyword 검색어
     * @return LIKE 패턴. 검색어가 없으면 모든 값에 맞는 "%"
     */
    private String toLikePattern(String keyword) {
        if (keyword == null) {
            return "%";
        }
        // %, _ 를 글자 그대로 찾도록 ! 를 붙인다.
        String escaped = keyword.strip().replaceFirst("^#", "").toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

    /**
     * 문제를 숨기거나 숨김을 해제한다.
     *
     * @param problemId 문제 ID
     * @param request   숨김 여부와 사유
     * @return 변경된 문제
     * @throws BusinessException PROBLEM_NOT_FOUND: 문제가 없을 때,
     *                           CANCELED_PROBLEM: 취소됐거나 임시 저장 상태일 때,
     *                           ALREADY_PROCESSED: 이미 숨겼거나, 숨기지 않은 문제를 해제할 때
     */
    @Transactional
    public AdminProblemResponse changeVisibility(Long problemId, AdminProblemVisibilityRequest request) {
        Problem problem = problemRepository.findByIdForAdminUpdate(problemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));

        if (problem.getStatus() == ProblemStatus.DRAFT || problem.getStatus() == ProblemStatus.CANCELED) {
            throw new BusinessException(ErrorCode.CANCELED_PROBLEM);
        }

        boolean hidden = problem.getStatus() == ProblemStatus.HIDDEN;
        // 숨긴 문제를 다시 숨기거나, 보이는 문제를 해제하는 요청은 거절한다.
        if (hidden != request.visible()) {
            throw new BusinessException(ErrorCode.ALREADY_PROCESSED);
        }

        if (request.visible()) {
            problem.unhide(LocalDateTime.now());
        } else {
            problem.hide();
        }

        return AdminProblemResponse.from(problem);
    }
}