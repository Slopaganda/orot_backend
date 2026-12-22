package com.slop.orot.domain.evaluation.repository;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.entity.EvaluationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {
    // 풀이에 해당하는 평가 정보
    Optional<Evaluation> findBySubmissionSubmissionId(Long submissionId);

    // 풀이에 해당하는 평가들을 한번에 가져와서 매핑(N+1 방지용)
    List<Evaluation> findBySubmissionSubmissionIdIn(Collection<Long> submissionIds);

    // [EVAL-002] 평가할 차례인 평가 ID를 오래된 순으로 꺼낸다.
    @Query("select e.evaluationId from Evaluation e where e.status = :status order by e.evaluationId")
    List<Long> findIdsByStatus(@Param("status") EvaluationStatus status, Pageable pageable);

    // [EVAL-002, 003] 평가에 쓸 답안과 문제를 한 번에 읽는다.
    @Query("""
            select e from Evaluation e
            join fetch e.submission s
            join fetch s.problem
            where e.evaluationId = :evaluationId
            """)
    Optional<Evaluation> findWithSubmissionAndProblemById(@Param("evaluationId") Long evaluationId);

    // [EVAL-004] 결과를 쓰기 전에 평가와 풀이를 함께 잠근다. 같은 평가를 두 번 기록하지 않는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Evaluation e join fetch e.submission where e.evaluationId = :evaluationId")
    Optional<Evaluation> findByIdForUpdate(@Param("evaluationId") Long evaluationId);

    // 실패 횟수가 범위 안인 FAILED 평가 중 실패 뒤 정해진 시간이 지난 것을 잠그고 읽는다. 자동 재시도에 쓴다.
    // 관리자가 재시도한 평가(requeued)는 자동으로 다시 돌리지 않는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select e from Evaluation e
            where e.status = com.slop.orot.domain.evaluation.entity.EvaluationStatus.FAILED
              and e.requeued = false
              and e.retryCount >= :minFailures and e.retryCount < :maxFailures
              and e.evaluatedAt <= :failedBefore
            order by e.evaluationId
            """)
    List<Evaluation> findRequeueableForUpdate(@Param("minFailures") int minFailures,
                                              @Param("maxFailures") int maxFailures,
                                              @Param("failedBefore") LocalDateTime failedBefore,
                                              Pageable pageable);

    // [ADMIN-002] FAILED 평가를 최근 순으로 읽는다. 풀이·문제를 함께 읽어 N+1을 막는다.
    @Query("""
            select e from Evaluation e
            join fetch e.submission s
            join fetch s.problem
            where e.status = com.slop.orot.domain.evaluation.entity.EvaluationStatus.FAILED
            order by e.evaluationId desc
            """)
    List<Evaluation> findFailedWithSubmission();
}
