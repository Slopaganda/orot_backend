package com.slop.orot.domain.answerreview.repository;

import com.slop.orot.domain.answerreview.entity.FavoriteSubmission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface FavoriteSubmissionRepository extends JpaRepository<FavoriteSubmission, Long> {

    // 관심 풀이로 담는다. 이미 담았거나 동시에 두 번 요청돼도 오류 없이 한 번만 담긴다.
    @Modifying
    @Query(value = """
            insert into tbl_favorite_submission (submission_id)
            values (:submissionId)
            on conflict (submission_id) do nothing
            """, nativeQuery = true)
    void addIfAbsent(@Param("submissionId") Long submissionId);

    // 관심 풀이에서 뺀다. 이 기업의 문제가 아니거나 담지 않은 풀이면 지울 행이 없어 그대로 넘어간다.
    @Modifying
    @Query("""
            delete from FavoriteSubmission f
            where f.submission.submissionId in (
                    select s.submissionId from Submission s
                    where s.submissionId = :submissionId
                      and s.problem.problemId = :problemId
                      and s.problem.company.companyId = :companyId)
            """)
    void deleteOwn(@Param("companyId") Long companyId, @Param("problemId") Long problemId,
                   @Param("submissionId") Long submissionId);

    // 주어진 풀이들 중 담은 풀이의 ID만 한 번에 읽는다. 통과 답안 목록의 favorite 표시에 쓴다.
    @Query("select f.submission.submissionId from FavoriteSubmission f where f.submission.submissionId in :submissionIds")
    List<Long> findFavoriteSubmissionIds(@Param("submissionIds") Collection<Long> submissionIds);

    // 이 기업이 담은 풀이를 최근에 담은 순서로 읽는다. 풀이와 문제를 함께 가져와 N+1을 막는다.
    // 답안 상세를 열 수 없는 풀이(마감 문제가 아니거나 AI 평가가 남은 문제)는 상세와 같은 기준으로 뺀다.
    @Query(value = """
            select f from FavoriteSubmission f
            join fetch f.submission s
            join fetch s.problem p
            where p.company.companyId = :companyId
              and p.status = com.slop.orot.domain.problem.entity.ProblemStatus.CLOSED
              and s.status = com.slop.orot.domain.submission.entity.SubmissionStatus.PASSED
              and not exists (
                    select 1 from Submission e
                    where e.problem = p
                      and e.status in (com.slop.orot.domain.submission.entity.SubmissionStatus.SUBMITTED,
                                       com.slop.orot.domain.submission.entity.SubmissionStatus.EVALUATING))
            order by f.createdAt desc, f.favoriteSubmissionId desc
            """,
            countQuery = """
            select count(f) from FavoriteSubmission f
            join f.submission s
            join s.problem p
            where p.company.companyId = :companyId
              and p.status = com.slop.orot.domain.problem.entity.ProblemStatus.CLOSED
              and s.status = com.slop.orot.domain.submission.entity.SubmissionStatus.PASSED
              and not exists (
                    select 1 from Submission e
                    where e.problem = p
                      and e.status in (com.slop.orot.domain.submission.entity.SubmissionStatus.SUBMITTED,
                                       com.slop.orot.domain.submission.entity.SubmissionStatus.EVALUATING))
            """)
    Page<FavoriteSubmission> findReviewable(@Param("companyId") Long companyId, Pageable pageable);
}
