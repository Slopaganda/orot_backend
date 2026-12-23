package com.slop.orot.domain.statistics.repository;

import com.slop.orot.domain.practice.entity.PracticeSubmission;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

// 기존 평가 도메인의 Repository와 서비스를 바꾸지 않고 계산에 필요한 값만 읽는다.
public interface StatisticsEvaluationRepository extends Repository<PracticeSubmission, Long> {

    @Query("""
            select new com.slop.orot.domain.statistics.repository.GrowthFeedbackData(
                s.practiceSubmissionId, s.totalScore, s.passed, s.summary, coalesce(s.evaluatedAt, s.createdAt))
            from PracticeSubmission s
            where s.user.userId = :userId
              and s.status = com.slop.orot.domain.practice.entity.PracticeSubmissionStatus.DONE
            order by coalesce(s.evaluatedAt, s.createdAt) desc, s.practiceSubmissionId desc
            """)
    List<GrowthFeedbackData> findRecentPracticeFeedback(@Param("userId") Long userId, Pageable pageable);

    @Query("""
            select new com.slop.orot.domain.statistics.repository.GrowthFeedbackData(
                e.evaluationId, null, e.passed, e.participantFeedback, coalesce(e.evaluatedAt, e.createdAt))
            from Evaluation e join e.submission s
            where s.user.userId = :userId
              and e.status = com.slop.orot.domain.evaluation.entity.EvaluationStatus.DONE
              and s.status in (com.slop.orot.domain.submission.entity.SubmissionStatus.PASSED,
                               com.slop.orot.domain.submission.entity.SubmissionStatus.FAILED)
            order by coalesce(e.evaluatedAt, e.createdAt) desc, e.evaluationId desc
            """)
    List<GrowthFeedbackData> findRecentCompanyFeedback(@Param("userId") Long userId, Pageable pageable);

    @Transactional(readOnly = true)
    @Query("""
            select s.user.userId from PracticeSubmission s
            where s.practiceSubmissionId = :submissionId
              and s.status = com.slop.orot.domain.practice.entity.PracticeSubmissionStatus.DONE
            """)
    Optional<Long> findCompletedPracticeUserId(@Param("submissionId") Long submissionId);

    @Transactional(readOnly = true)
    @Query("""
            select s.user.userId from Evaluation e join e.submission s
            where e.evaluationId = :evaluationId
              and e.status = com.slop.orot.domain.evaluation.entity.EvaluationStatus.DONE
              and s.status in (com.slop.orot.domain.submission.entity.SubmissionStatus.PASSED,
                               com.slop.orot.domain.submission.entity.SubmissionStatus.FAILED)
            """)
    Optional<Long> findCompletedCompanyUserId(@Param("evaluationId") Long evaluationId);

    @Query("""
            select new com.slop.orot.domain.statistics.repository.PracticeEvaluationData(
                s.practiceSubmissionId, p.practiceProblemId, p.field.fieldId,
                p.difficulty, s.totalScore, s.passed, s.createdAt)
            from PracticeSubmission s
            join s.practiceProblem p
            where s.user.userId = :userId
              and s.status = com.slop.orot.domain.practice.entity.PracticeSubmissionStatus.DONE
            order by s.practiceSubmissionId
            """)
    List<PracticeEvaluationData> findCompletedPractice(@Param("userId") Long userId);

    // 잘못된 기존 데이터에 분야가 없어도 누락시키지 않고 Reader에서 오류로 처리한다.
    @Query("""
            select new com.slop.orot.domain.statistics.repository.CompanyEvaluationData(
                e.evaluationId, p.problemId, pf.field.fieldId, e.passed, s.submittedAt)
            from Evaluation e
            join e.submission s
            join s.problem p
            left join ProblemField pf on pf.problem = p
            where s.user.userId = :userId
              and e.status = com.slop.orot.domain.evaluation.entity.EvaluationStatus.DONE
              and s.status in (com.slop.orot.domain.submission.entity.SubmissionStatus.PASSED,
                               com.slop.orot.domain.submission.entity.SubmissionStatus.FAILED)
            order by e.evaluationId, pf.field.fieldId
            """)
    List<CompanyEvaluationData> findCompletedCompany(@Param("userId") Long userId);
}
