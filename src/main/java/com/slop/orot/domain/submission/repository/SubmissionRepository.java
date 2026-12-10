package com.slop.orot.domain.submission.repository;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    // [SUB-001, 005] 이미 참여한 행을 확인한다.
    // 문제id와 유저id를 기준으로 제출 정보를 조회한다.
    Optional<Submission> findByProblemProblemIdAndUserUserId(Long problemId, Long userId);

    // [SUB-001, 003, 005] 제출id와 유저id를 기준으로 제출 정보를 조회한다, 다른 사람의 풀이는 조회되지 않는다.
    Optional<Submission> findBySubmissionIdAndUserUserId(Long submissionId, Long userId);

    // [SUB-002, USER-002] 익명 번호 중복 확인
    boolean existsByAnonymousNo(String anomymousNo);

    // [SUB-003] 내 풀이 목록. problem을 함께 가져와 문제 제목 조회 때 N+1이 나지 않게 한다.
    //
    @Query(value = """
            select s from Submission s
            join fetch s.problem
            where s.user.userId = :userId
              and (:problemId is null or s.problem.problemId = :problemId)
              and (:status is null or s.status = :status)
            """,
            countQuery = """
            select count(s) from Submission s
            where s.user.userId = :userId
              and (:problemId is null or s.problem.problemId = :problemId)
              and (:status is null or s.status = :status)
            """)
    Page<Submission> findMine(@Param("userId") Long userId,
                              @Param("problemId") Long problemId,
                              @Param("status") SubmissionStatus status,
                              Pageable pageable);

    // [SUB-006] 출제 기업의 첨부 접근 확인. AI 평가를 통과해 전달된 풀이만 허용한다.
    @Query("""
            select count(s) > 0 from Submission s
            where s.submissionId = :submissionId
              and s.problem.company.member.memberId = :memberId
              and s.status = com.slop.orot.domain.submission.entity.SubmissionStatus.PASSED
            """)
    boolean existsPassedByOwnerCompany(@Param("submissionId") Long submissionId,
                                       @Param("memberId") Long memberId);

}
