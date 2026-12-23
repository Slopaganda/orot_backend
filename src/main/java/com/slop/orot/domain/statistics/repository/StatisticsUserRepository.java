package com.slop.orot.domain.statistics.repository;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface StatisticsUserRepository extends Repository<User, Long> {

    @Transactional(readOnly = true, timeout = 30)
    @Query("select max(u.userId) from User u")
    Optional<Long> findMaximumUserId();

    // 평가 ID나 완료 시각 대신 사용자 ID로 순회한다. 늦게 완료된 오래된 평가도 다음 순회에서 잡힌다.
    @Transactional(readOnly = true, timeout = 30)
    @Query("""
            select u.userId from User u
            where u.userId > :afterUserId and u.userId <= :maximumUserId
              and (exists (
                select s.practiceSubmissionId from PracticeSubmission s
                where s.user = u
                  and s.status = com.slop.orot.domain.practice.entity.PracticeSubmissionStatus.DONE
              ) or exists (
                select e.evaluationId from Evaluation e join e.submission s
                where s.user = u
                  and e.status = com.slop.orot.domain.evaluation.entity.EvaluationStatus.DONE
                  and s.status in (com.slop.orot.domain.submission.entity.SubmissionStatus.PASSED,
                                   com.slop.orot.domain.submission.entity.SubmissionStatus.FAILED)
              ))
            order by u.userId
            """)
    List<Long> findCompletedUserIdsAfter(@Param("afterUserId") Long afterUserId,
                                         @Param("maximumUserId") Long maximumUserId, Pageable pageable);

    // 역량 행이 아직 없는 사용자도 잠근다. 같은 사용자의 통계 갱신은 한 번에 하나만 진행한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.userId = :userId")
    Optional<User> findByIdForUpdate(@Param("userId") Long userId);
}
