package com.slop.orot.domain.problem.service;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.problem.dto.ProblemCreateRequest;
import com.slop.orot.domain.problem.dto.ProblemCreateResponse;
import com.slop.orot.domain.problem.dto.ProblemPublishResponse;
import com.slop.orot.domain.problem.dto.ProblemUpdateRequest;
import com.slop.orot.domain.problem.dto.ProblemUpdateResponse;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemField;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemFieldRepository;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProblemService {

    private final ProblemRepository problemRepository;
    private final CompanyRepository companyRepository;
    private final FieldRepository fieldRepository;
    private final ProblemFieldRepository problemFieldRepository;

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
        Company company = companyRepository.findByMemberMemberId(memberId)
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
        Company company = companyRepository.findByMemberMemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 수정할 문제 조회
        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));

        // 본인 기업의 문제만 수정 가능
        if (!problem.getCompany().getCompanyId().equals(company.getCompanyId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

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
     * 화면에 입력된 최신 값을 수정(임시 저장)으로 먼저 반영한 뒤, 문제를 게시한다.
     * 게시하면 모집 중(OPEN)이 된다. 중간에 하나라도 실패하면 수정 내용도 함께 취소된다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 게시할 문제 ID
     * @param request   수정 요청과 같은 값(제목, 상황, 요구사항, 평가 기준, 마감일, 제한 시간, 태그, 분야 이름)
     * @return 게시된 문제의 ID와 게시 시각
     * @throws BusinessException 수정 단계에서 실패할 때(기업·문제·분야 없음, 남의 문제, 임시 저장 상태 아님),
     *                           승인되지 않은 기업일 때, 필수 항목이 비어 있을 때, 마감일이 1일 이후가 아닐 때
     */
    @Transactional
    public ProblemPublishResponse publishProblem(Long memberId, Long problemId, ProblemUpdateRequest request) {
        // 최신 값을 먼저 수정(임시 저장)으로 반영한다.
        updateProblem(memberId, problemId, request);

        Company company = companyRepository.findByMemberMemberId(memberId).orElseThrow();
        Problem problem = problemRepository.findById(problemId).orElseThrow();

        // 승인(APPROVED)된 기업만 게시 가능
        if (company.getProcessStatus() != CompanyStatus.APPROVED) {
            throw new BusinessException(ErrorCode.COMPANY_NOT_APPROVED);
        }

        // 저장된 내용에 필수 항목이 모두 채워져 있어야 게시 가능
        if (!StringUtils.hasText(problem.getSituation())
                || !StringUtils.hasText(problem.getRequirement())
                || !StringUtils.hasText(problem.getCriteria())
                || problem.getDeadlineAt() == null
                || !problemFieldRepository.existsByProblem(problem)
                || problem.getTags().isEmpty()) {
            throw new BusinessException(ErrorCode.PROBLEM_INCOMPLETE);
        }

        // 게시 시점에도 마감일이 현재로부터 1일 이상 남아 있어야 한다
        if (problem.getDeadlineAt().isBefore(LocalDateTime.now().plusDays(1))) {
            throw new BusinessException(ErrorCode.INVALID_DEADLINE);
        }

        // 모집 중(OPEN)으로 바꾸고 게시 시각을 기록한다
        problem.publish();

        // 게시된 문제 ID와 게시 시각을 응답으로 반환
        return ProblemPublishResponse.from(problem);
    }
}
