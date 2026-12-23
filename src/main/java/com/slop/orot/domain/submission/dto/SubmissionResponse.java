package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.entity.EvaluationStatus;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.problem.dto.user.ProblemUserDetailResponse.CompanyInfo;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionFile;
import com.slop.orot.domain.submission.entity.SubmissionStatus;

import java.time.LocalDateTime;
import java.util.List;

// [SUB-001, 002, 003] 참여자 본인용 상세 응답. 기업용 응답은 따로 만든다(블라인드 규칙).
// expired: 제출하지 못하고 마감이 지난 풀이. 만료 처리(1분마다) 전이면 status는 아직 DRAFT일 수 있다.
// problem: 풀이 화면의 문제 카드. 참여자용 문제 상세는 비공개 문제의 본문을 숨기므로, 참여한 본인에게는 여기서 내려준다.
public record SubmissionResponse(
        Long submissionId,
        Long problemId,
        ProblemInfo problem,
        SubmissionStatus status,
        boolean expired,
        String content,
        String aiUsage,
        String anonymousNo,
        LocalDateTime deadlineAt,
        LocalDateTime submittedAt,
        LocalDateTime updatedAt,
        EvaluationStatus evaluationStatus,
        List<AttachmentResponse> attachments
) {
    // 풀이 화면의 문제 카드. 평가 기준(criteria)은 출제 기업만 보므로 넣지 않는다(블라인드 규칙).
    public record ProblemInfo(
            String title,
            String companyName,
            List<String> fieldNames,
            List<String> tags,
            String situation,
            String requirement,
            Integer timeLimitMinutes,
            LocalDateTime deadlineAt,
            CompanyInfo company
    ) {
        static ProblemInfo from(Problem problem, List<String> fieldNames) {
            Company company = problem.getCompany();
            return new ProblemInfo(
                    problem.getTitle(),
                    problem.getCompany().getCompanyName(),
                    fieldNames,
                    problem.getTags().stream().sorted().toList(),
                    problem.getSituation(),
                    problem.getRequirement(),
                    problem.getTimeLimitMinutes(),
                    problem.getDeadlineAt(),
                    // 출제 기업 보기 창용. 문제 상세(ProblemUserDetailResponse)와 같은 모양이고, 마감된 문제도 풀이는 열 수 있어서 여기서 준다.
                    new CompanyInfo(company.getCompanyName(), company.getImageUrl(),
                            company.getIndustry(), company.getIntroduction()));
        }
    }

    // evaluation은 평가가 시작되기 전이면 null
    public static SubmissionResponse from(Submission s, List<String> fieldNames, Evaluation evaluation,
                                          List<SubmissionFile> files, LocalDateTime now) {
        return new SubmissionResponse(
                s.getSubmissionId(),
                s.getProblem().getProblemId(),
                ProblemInfo.from(s.getProblem(), fieldNames),
                s.getStatus(),
                s.isExpired(now),
                s.getContent(),
                s.getAiUsage(),
                s.getAnonymousNo(),
                s.getDeadlineAt(),
                s.getSubmittedAt(),
                s.getUpdatedAt(),
                evaluation == null ? null : evaluation.getStatus(),
                files.stream().map(AttachmentResponse::from).toList()
        );
    }
}