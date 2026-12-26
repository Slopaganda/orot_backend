package com.slop.orot.domain.problem.service;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.evaluation.support.CriteriaParser;
import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.problem.dto.company.ProblemListRequest;
import com.slop.orot.domain.problem.dto.company.ProblemListResponse;
import com.slop.orot.domain.problem.dto.company.ProblemSummaryResponse;
import com.slop.orot.domain.problem.dto.company.ProblemCreateRequest;
import com.slop.orot.domain.problem.dto.company.ProblemCreateResponse;
import com.slop.orot.domain.problem.dto.company.ProblemDetailResponse;
import com.slop.orot.domain.problem.dto.company.ProblemPublishResponse;
import com.slop.orot.domain.problem.dto.company.ProblemUpdateRequest;
import com.slop.orot.domain.problem.dto.company.ProblemUpdateResponse;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemField;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemFieldRepository;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProblemService {

    // 기업 문제 목록의 기본 페이지 크기. 화면이 한 번에 10개를 보여 준다
    private static final int DEFAULT_MY_PAGE_SIZE = 10;

    // 기업 목록에 보여 주는 상태. 취소(CANCELED)·숨김(HIDDEN) 문제는 제외한다.
    private static final EnumSet<ProblemStatus> MY_LIST_STATUSES =
            EnumSet.of(ProblemStatus.DRAFT, ProblemStatus.OPEN, ProblemStatus.CLOSED);

    // 참여자 수에 세는 풀이 상태. 제출한 풀이만 센다.
    private static final EnumSet<SubmissionStatus> PARTICIPANT_STATUSES = EnumSet.of(
            SubmissionStatus.SUBMITTED, SubmissionStatus.EVALUATING, SubmissionStatus.FAILED, SubmissionStatus.PASSED);

    private final ProblemRepository problemRepository;
    private final CompanyRepository companyRepository;
    private final FieldRepository fieldRepository;
    private final ProblemFieldRepository problemFieldRepository;
    private final SubmissionRepository submissionRepository;
    private final CriteriaParser criteriaParser;

    /**
     * 문제를 초안(DRAFT)으로 저장하며, 승인(APPROVED)된 기업만 출제할 수 있다.
     * 처음에는 작성 요청에 담긴 제목, 상황, 마감일, 풀이 제한 시간만 저장한다.
     * 요구사항과 평가 기준 등 나머지 항목은 이후 수정(임시 저장)에서 추가한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  제목(필수), 상황, 마감일, 풀이 제한 시간
     * @return 저장된 문제의 ID와 마지막 수정 시각
     * @throws BusinessException 기업 정보가 없거나 승인되지 않은 기업일 때
     */
    @Transactional
    public ProblemCreateResponse createProblem(Long memberId, ProblemCreateRequest request) {
        // 로그인한 회원의 기업 정보 조회
        Company company = companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 승인(APPROVED)된 기업만 출제 가능
        if (company.getProcessStatus() != CompanyStatus.APPROVED) {
            throw new BusinessException(ErrorCode.COMPANY_NOT_APPROVED);
        }

        Problem problem = Problem.builder()
                .company(company)
                .title(request.title())
                .situation(request.situation())
                .deadlineAt(request.deadlineAt())
                .timeLimitMinutes(request.timeLimitMinutes())
                .build();

        // 저장 후 생성된 문제 ID와 마지막 수정 시각을 응답으로 반환
        return ProblemCreateResponse.from(problemRepository.save(problem));
    }

    /**
     * 임시 저장(DRAFT) 중인 문제의 모든 항목(태그·분야 포함)을 요청 값으로 바꿔 저장한다.
     * 본인 문제만 수정할 수 있으며, 이미 게시, 마감된 문제는 수정 불가능하다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 수정할 문제 ID
     * @param request   제목(필수), 상황, 요구사항, 평가 기준, 마감일, 풀이 제한 시간, 태그, 분야 이름
     * @return 수정된 문제의 ID와 마지막 수정 시각
     * @throws BusinessException 기업 정보나 문제나 분야가 없을 때, 남의 문제일 때, 임시 저장 상태가 아닐 때
     */
    @Transactional
    public ProblemUpdateResponse updateProblem(Long memberId, Long problemId, ProblemUpdateRequest request) {
        // 로그인한 회원의 기업 정보 조회
        Company company = companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 본인 기업의 문제만 잠그고 조회. 게시와 겹치면 먼저 온 요청이 끝난 뒤의 최신 상태를 읽는다.
        // 못 찾으면 잠금 없이 존재 여부를 확인해, 남의 문제(403)와 없는 문제(404)를 구분한다.
        Problem problem = problemRepository.findByIdForUpdate(problemId, company.getCompanyId())
                .orElseThrow(() -> new BusinessException(problemRepository.existsById(problemId)
                        ? ErrorCode.ACCESS_DENIED
                        : ErrorCode.PROBLEM_NOT_FOUND));

        // 임시 저장(DRAFT) 상태일 때만 수정 가능
        if (problem.getStatus() != ProblemStatus.DRAFT) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_EDITABLE);
        }

        // 요청한 분야 이름이 모두 존재하는지 확인
        List<Field> fields = fieldRepository.findByFieldNameIn(request.fieldNames());
        if (fields.size() != request.fieldNames().size()) {
            throw new BusinessException(ErrorCode.FIELD_NOT_FOUND);
        }

        // 기존 분야 연결을 먼저 지우고 요청한 분야로 다시 저장
        problemFieldRepository.deleteAllByProblem(problem);
        problemFieldRepository.saveAll(fields.stream()
                .map(field -> ProblemField.builder().problem(problem).field(field).build())
                .toList());

        // 값을 바꾸면 트랜잭션이 끝날 때 변경 감지로 UPDATE가 나간다
        problem.update(request.title(), request.situation(), request.requirement(),
                request.criteria(), request.deadlineAt(), request.timeLimitMinutes(), request.tags());

        // 수정 후 문제 ID와 마지막 수정 시각을 응답으로 반환
        // 바로 UPDATE를 보내 updatedAt을 갱신해야 응답에 수정된 시각이 담긴다
        problemRepository.flush();

        // 수정된 문제 ID와 마지막 수정 시각을 응답으로 반환
        return ProblemUpdateResponse.from(problem);
    }

    /**
     * 임시 저장 문제를 삭제한다. 행은 지우지 않고 CANCELED로 바꾼다.
     * 이미 삭제한 문제를 다시 삭제하면 아무것도 하지 않는다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 삭제할 문제 ID
     * @throws BusinessException 기업 정보나 문제가 없을 때(남의 문제 포함), 게시된 적이 있는 문제일 때
     */
    @Transactional
    public void deleteProblem(Long memberId, Long problemId) {
        Company company = companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 게시와 겹치지 않게 잠그고 조회한다. 남의 문제는 있는지 알려 주지 않으려고 없는 문제와 같이 404로 답한다.
        Problem problem = problemRepository.findByIdForUpdate(problemId, company.getCompanyId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));

        if (problem.getStatus() == ProblemStatus.CANCELED) {
            return;
        }
        if (problem.getStatus() != ProblemStatus.DRAFT) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_EDITABLE);
        }
        problem.cancel();
    }

    /**
     * 화면에 입력된 최신 값을 수정(임시 저장)으로 먼저 반영한 뒤, 문제를 게시한다.
     * 게시하면 모집 중(OPEN)이 된다. 중간에 하나라도 실패하면 수정 내용도 함께 취소된다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 게시할 문제 ID
     * @param request   수정 요청과 같은 값(제목, 상황, 요구사항, 평가 기준, 마감일, 제한 시간, 태그, 분야 이름)
     * @return 게시된 문제의 ID와 게시 시각
     * @throws BusinessException 수정 단계에서 실패할 때(기업·문제·분야 없음, 남의 문제, 임시 저장 상태 아님),
     *                           승인되지 않은 기업일 때, 필수 항목이 비어 있을 때
     */
    @Transactional
    public ProblemPublishResponse publishProblem(Long memberId, Long problemId, ProblemUpdateRequest request) {
        // 최신 값을 먼저 수정(임시 저장)으로 반영한다.
        updateProblem(memberId, problemId, request);

        Company company = companyRepository.findByMember_MemberId(memberId).orElseThrow();
        Problem problem = problemRepository.findById(problemId).orElseThrow();

        // 승인(APPROVED)된 기업만 게시 가능
        if (company.getProcessStatus() != CompanyStatus.APPROVED) {
            throw new BusinessException(ErrorCode.COMPANY_NOT_APPROVED);
        }

        // 저장된 내용에 필수 항목이 모두 채워져 있어야 게시 가능. 평가 기준은 "꼭 포함"에 내용이 있어야 한다
        if (!StringUtils.hasText(problem.getSituation())
                || !StringUtils.hasText(problem.getRequirement())
                || !criteriaParser.hasRequiredContent(problem.getCriteria())
                || problem.getDeadlineAt() == null
                || !problemFieldRepository.existsByProblem(problem)
                || problem.getTags().isEmpty()) {
            throw new BusinessException(ErrorCode.PROBLEM_INCOMPLETE);
        }

        // 모집 중(OPEN)으로 바꾸고 게시 시각을 기록한다
        problem.publish();

        // 게시된 문제 ID와 게시 시각을 응답으로 반환
        return ProblemPublishResponse.from(problem);
    }

    /**
     * 로그인한 기업의 문제 한 건을 조회한다.
     * 임시 저장한 문제를 이어서 수정할 때 사용한다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 조회할 문제 ID
     * @return 수정 요청 항목 전체와 상태, 마지막 수정 시각
     * @throws BusinessException 기업 정보나 문제가 없을 때, 남의 문제일 때
     */
    // 본문, 분야, 태그를 나눠 읽으므로, 중간에 저장돼도 섞이지 않게 같은 시점의 값을 읽는다
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProblemDetailResponse getMyProblem(Long memberId, Long problemId) {
        // 로그인한 회원의 기업 정보 조회
        Company company = companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 수정하지 않는 조회라 잠금 없이 읽는다
        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));

        // 본인 기업의 문제만 볼 수 있다. 남의 문제는 403
        if (!problem.getCompany().getCompanyId().equals(company.getCompanyId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        // 문제에 연결된 분야를 조회해 이름만 모은다
        Set<String> fieldNames = problemFieldRepository.findAllWithField(problem).stream()
                .map(problemField -> problemField.getField().getFieldName())
                .collect(Collectors.toSet());

        // 제출한 풀이 수. 목록과 같은 기준으로 세고, 제출이 없으면 0
        long participantCount = submissionRepository.countParticipants(List.of(problemId), PARTICIPANT_STATUSES).stream()
                .mapToLong(SubmissionRepository.ParticipantCount::getParticipantCount)
                .sum();

        // 저장된 항목 전체와 태그, 분야 이름, 게시일, 제출 수를 응답으로 반환
        return ProblemDetailResponse.from(problem, fieldNames, participantCount);
    }

    /**
     * 로그인한 기업이 출제한 문제 목록을 최근 수정순으로 조회한다.
     * 상태는 임시 저장(DRAFT), 모집 중(OPEN), 마감(CLOSED)만 다룬다.
     * 참여자 수는 한 번에 집계해 읽는다(N+1 방지). 페이지 번호는 0부터 시작한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  상태, 페이지 번호·크기
     * @return 문제 목록과 페이지 정보
     * @throws BusinessException 기업 정보가 없을 때, 상태가 DRAFT·OPEN·CLOSED가 아닐 때
     */
    // 문제 목록과 참여자 수를 따로 읽으므로, 중간에 제출이 들어와도 섞이지 않게 같은 시점의 값을 읽는다
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProblemListResponse getMyProblems(Long memberId, ProblemListRequest request) {
        // 로그인한 회원의 기업 정보 조회
        Company company = companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 목록에 없는 상태(CANCELED, HIDDEN 등)를 고르면 400
        if (!MY_LIST_STATUSES.contains(request.status())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        // 페이지는 0부터, 크기를 보내지 않으면 10개
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_MY_PAGE_SIZE : request.size();

        // 상태마다 정렬이 다르다. 같은 값이 겹쳐도 순서가 흔들리지 않게 문제 ID를 마지막 기준으로 덧붙인다
        Sort sort = switch (request.status()) {
            // 임시 저장: 마지막 저장 최신순
            case DRAFT -> Sort.by(Sort.Direction.DESC, "updatedAt");
            // 모집 중: 마감 임박순
            case OPEN -> Sort.by(Sort.Direction.ASC, "deadlineAt");
            // 모집 마감: 최근 마감순
            default -> Sort.by(Sort.Direction.DESC, "deadlineAt");
        };
        sort = sort.and(Sort.by(Sort.Direction.DESC, "problemId"));

        // 본인 기업의 문제를 고른 상태, 검색어, 분야로 조회
        Page<Problem> problems = problemRepository.searchMine(
                company.getCompanyId(), request.status(), toLikePattern(request.keyword()),
                StringUtils.hasText(request.field()) ? request.field().trim() : "",
                PageRequest.of(page, size, sort));

        // 이 페이지에 나온 문제 ID만 모은다
        List<Long> problemIds = problems.getContent().stream().map(Problem::getProblemId).toList();

        // 참여자 수는 문제마다 세지 않고 한 번에 집계해 읽는다(N+1 방지). 제출이 없는 문제는 맵에 없다
        Map<Long, Long> participantCounts = problemIds.isEmpty() ? Map.of()
                : submissionRepository.countParticipants(problemIds, PARTICIPANT_STATUSES).stream()
                .collect(Collectors.toMap(
                        SubmissionRepository.ParticipantCount::getProblemId,
                        SubmissionRepository.ParticipantCount::getParticipantCount));

        // 분야는 한 번에 읽어 문제별로 모은다(N+1 방지)
        Map<Long, List<String>> fieldNames = problems.getContent().isEmpty() ? Map.of()
                : problemFieldRepository.findAllWithFieldByProblems(problems.getContent()).stream()
                .collect(Collectors.groupingBy(
                        pf -> pf.getProblem().getProblemId(),
                        Collectors.mapping(pf -> pf.getField().getFieldName(), Collectors.toList())));

        // 집계에 없는 문제는 참여자 0명으로 채워 응답 한 줄로 만든다
        List<ProblemSummaryResponse> items = problems.getContent().stream()
                .map(problem -> ProblemSummaryResponse.from(problem,
                        participantCounts.getOrDefault(problem.getProblemId(), 0L),
                        fieldNames.getOrDefault(problem.getProblemId(), List.of())))
                .toList();

        // 문제 목록과 페이지 번호·크기, 조건에 맞는 전체 문제 수·전체 페이지 수를 응답으로 반환
        return new ProblemListResponse(items, page, size, problems.getTotalElements(), problems.getTotalPages());
    }

    // 검색어를 소문자 LIKE 패턴으로 바꾼다. 검색어가 없으면 모든 값에 맞는 "%"를 돌려준다.
    private String toLikePattern(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return "%";
        }
        String escaped = keyword.trim().toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }
}
