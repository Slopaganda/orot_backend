package com.slop.orot.domain.practice.repository;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;
import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PracticeSubmissionRepository extends JpaRepository<PracticeSubmission, Long> {

    /**
     * 풀이 단건 조회
     * 응답에 문제와 분야 이름이 필요하고 본인 풀이인지도 확인해야 해서 문제, 분야, 참여자를 함께 읽어 온다.
     *
     * @param practiceSubmissionId 조회할 풀이 ID
     * @return 풀이, 없으면 빈 Optional
     * */
    @Query("""
            select s
            from PracticeSubmission s
            join fetch s.practiceProblem p
            join fetch p.field
            join fetch s.user
            where s.practiceSubmissionId = :practiceSubmissionId
            """)
    Optional<PracticeSubmission> findWithProblemById(@Param("practiceSubmissionId") Long practiceSubmissionId);

    /**
     * 참여자의 풀이 이력을 최신순으로 한 페이지 조회
     * 분야, 난이도, 통과 여부는 null이면 걸러 내지 않는다.
     * 통과 여부로 거르면 아직 채점이 끝나지 않은 풀이는 빠진다.
     *
     * @param userId 참여자 ID
     * @param fieldId 분야 ID, null이면 전체
     * @param difficulty 난이도, null이면 전체
     * @param passed 통과 여부, null이면 전체
     * @param pageable 페이지 번호와 크기
     * @return 문제와 분야가 함께 담긴 풀이 한 페이지
     * */
    @Query(value = """
            select s
            from PracticeSubmission s
            join fetch s.practiceProblem p
            join fetch p.field f
            where s.user.userId = :userId
              and (:fieldId is null or f.fieldId = :fieldId)
              and (:difficulty is null or p.difficulty = :difficulty)
              and (:passed is null or s.passed = :passed)
            order by s.createdAt desc, s.practiceSubmissionId desc
            """,
            countQuery = """
            select count(s)
            from PracticeSubmission s
            join s.practiceProblem p
            where s.user.userId = :userId
              and (:fieldId is null or p.field.fieldId = :fieldId)
              and (:difficulty is null or p.difficulty = :difficulty)
              and (:passed is null or s.passed = :passed)
            """)
    Page<PracticeSubmission> findPageByUserId(@Param("userId") Long userId,
                                              @Param("fieldId") Long fieldId,
                                              @Param("difficulty") Difficulty difficulty,
                                              @Param("passed") Boolean passed,
                                              Pageable pageable);

    /**
     * 주어진 상태에 있는 풀이의 ID를 제출 순서대로 조회
     * 서버가 켜질 때 평가 중(EVALUATING)에 멈춰 있는 풀이를 찾는 데 쓴다.
     *
     * @param status 찾을 상태
     * @return 풀이 ID 목록, 없으면 빈 목록
     * */
    @Query("""
            select s.practiceSubmissionId
            from PracticeSubmission s
            where s.status = :status
            order by s.practiceSubmissionId asc
            """)
    List<Long> findIdsByStatus(@Param("status") PracticeSubmissionStatus status);

    /**
     * 주어진 상태에 있는 풀이 중 기준 시각보다 먼저 제출된 풀이의 ID를 제출 순서대로 조회
     * 서버가 켜져 있는 동안 평가 중(EVALUATING)에 오래 멈춰 있는 풀이를 찾는 데 쓴다.
     *
     * @param status 찾을 상태
     * @param createdBefore 제출 시각의 기준
     * @return 풀이 ID 목록, 없으면 빈 목록
     * */
    @Query("""
            select s.practiceSubmissionId
            from PracticeSubmission s
            where s.status = :status
              and s.createdAt < :createdBefore
            order by s.practiceSubmissionId asc
            """)
    List<Long> findIdsByStatusAndCreatedAtBefore(@Param("status") PracticeSubmissionStatus status,
                                                 @Param("createdBefore") LocalDateTime createdBefore);

    /**
     * 채점할 풀이를 잠그고 조회
     * 같은 풀이의 채점 완료와 실패 기록이 겹치면, 먼저 잠근 쪽이 끝난 뒤에 나머지가 최신 상태를 읽는다.
     *
     * @param practiceSubmissionId 채점할 풀이 ID
     * @return 잠근 풀이, 없으면 빈 Optional
     * */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s
            from PracticeSubmission s
            where s.practiceSubmissionId = :practiceSubmissionId
            """)
    Optional<PracticeSubmission> findByIdForUpdate(@Param("practiceSubmissionId") Long practiceSubmissionId);

    /**
     * [ADMIN-003] 문제에 제출된 풀이가 있는지 확인
     *
     * @param practiceProblem 확인할 연습 문제
     * @return 상태와 관계없이 풀이가 하나라도 있으면 true
     * */
    boolean existsByPracticeProblem(PracticeProblem practiceProblem);

    /**
     * 참여자가 문제를 통과한 적이 있는지 확인
     *
     * @param user 확인할 참여자
     * @param practiceProblem 확인할 연습 문제
     * @return 통과한 풀이가 하나라도 있으면 true
     * */
    boolean existsByUserAndPracticeProblemAndPassedTrue(User user, PracticeProblem practiceProblem);
}
