package com.slop.orot.domain.submission.repository;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    // [SUB-005] 이 문제에 특정 상태의 풀이가 있는지. 취소 이력 확인에 쓴다.
    boolean existsByProblemProblemIdAndUserUserIdAndStatus(Long problemId, Long userId, SubmissionStatus status);

    // [SUB-001, 003, 005] 제출id와 유저id를 기준으로 제출 정보를 조회한다, 다른 사람의 풀이는 조회되지 않는다.
    Optional<Submission> findBySubmissionIdAndUserUserId(Long submissionId, Long userId);

    // [SUB-002, USER-002] 익명 번호 중복 확인
    boolean existsByAnonymousNo(String anomymousNo);

    // [SUB-003] 내 풀이 목록. problem과 company를 함께 가져와 문제 제목·기업명 조회 때 N+1이 나지 않게 한다.
    // statuses는 비우지 않고 넘긴다. 상태 조건이 없으면 서비스에서 모든 상태를 넣는다.
    // 검색어는 "%검색어%" 모양의 소문자 패턴이며 없으면 "%", 분야가 없으면 빈 문자열을 넘긴다.
    @Query(value = """
            select s from Submission s
            join fetch s.problem p
            join fetch p.company c
            where s.user.userId = :userId
              and (:problemId is null or p.problemId = :problemId)
              and s.status in :statuses
              and (lower(p.title) like :pattern escape '!'
                   or lower(c.companyName) like :pattern escape '!')
              and (:fieldName = '' or exists (
                    select 1 from ProblemField pf
                    where pf.problem = p and pf.field.fieldName = :fieldName))
            """,
            countQuery = """
            select count(s) from Submission s
            where s.user.userId = :userId
              and (:problemId is null or s.problem.problemId = :problemId)
              and s.status in :statuses
              and (lower(s.problem.title) like :pattern escape '!'
                   or lower(s.problem.company.companyName) like :pattern escape '!')
              and (:fieldName = '' or exists (
                    select 1 from ProblemField pf
                    where pf.problem = s.problem and pf.field.fieldName = :fieldName))
            """)
    Page<Submission> findMine(@Param("userId") Long userId,
                              @Param("problemId") Long problemId,
                              @Param("statuses") Collection<SubmissionStatus> statuses,
                              @Param("pattern") String pattern,
                              @Param("fieldName") String fieldName,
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

    // [SUB-001, 002, 005, 006] 본인 풀이만 쓰기 잠금을 걸고 읽는다. 저장·제출·취소·첨부가 겹쳐도 상태 확인이 한 번씩만 통과한다.
    // join fetch로 problem을 함께 읽으면 FOR UPDATE가 문제 행까지 잠가서, 같은 문제의 다른 참여자 요청이 줄을 선다.
    // 그래서 풀이 행만 잠그고, problem은 필요할 때 트랜잭션 안에서 지연 로딩으로 읽는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Submission s
            where s.submissionId = :submissionId and s.user.userId = :userId
            """)
    Optional<Submission> findByIdAndUserIdForUpdate(@Param("submissionId") Long submissionId,
                                                    @Param("userId") Long userId);

    // [SUB-001, 005] 참여하기에서 취소하지 않은 기존 풀이를 잠그고 읽는다. 취소한 풀이는 남겨 두므로 문제당 여러 행이 있을 수 있다.
    // 문제 행은 잠그지 않도록 problem을 join fetch하지 않는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Submission s
            where s.problem.problemId = :problemId and s.user.userId = :userId
              and s.status <> com.slop.orot.domain.submission.entity.SubmissionStatus.CANCELED
            """)
    Optional<Submission> findActiveByProblemIdAndUserIdForUpdate(@Param("problemId") Long problemId,
                                                           @Param("userId") Long userId);

    // [EVAL-001] 마감이 지난 문제의 제출(SUBMITTED) 풀이를 잠그고 읽는다.
    // 문제 행까지 잠그지 않도록 문제 조건은 서브쿼리로 건다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Submission s
            where s.status = com.slop.orot.domain.submission.entity.SubmissionStatus.SUBMITTED
              and s.problem.problemId in (
                    select p.problemId from Problem p
                    where p.deadlineAt <= :now and p.status in :problemStatuses)
            order by s.submissionId
            """)
    List<Submission> findSubmittedAfterDeadlineForUpdate(@Param("now") LocalDateTime now,
                                                         @Param("problemStatuses") Collection<ProblemStatus> problemStatuses,
                                                         Pageable pageable);

    // 마감이 지난 작성 중(DRAFT) 풀이를 한 번에 만료(EXPIRED)로 바꾼다.
    // 제한시간이 있는 문제는 사람마다 마감이 달라서, 문제 마감일이 아닌 풀이의 마감 시각(deadlineAt)으로 판단한다.
    // 풀이 내역이 마지막 저장 시각(updatedAt)으로 정렬되므로 updatedAt은 바꾸지 않는다.
    // 저장·제출·첨부 중이라 잠긴 풀이는 기다리지 않고 건너뛴다(SKIP LOCKED). 스케줄러 스레드를 다른 작업과 같이 쓰므로
    // 여기서 기다리면 문제 마감과 평가도 늦어진다. 건너뛴 풀이는 다음 실행(1분 뒤)에 만료된다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(nativeQuery = true, value = """
            update tbl_submission
            set status = 'EXPIRED'
            where status = 'DRAFT'
              and submission_id in (
                    select submission_id from tbl_submission
                    where status = 'DRAFT' and deadline_at <= :now
                    for update skip locked)
            """)
    int expireDrafts(@Param("now") LocalDateTime now);

    // [MATCH-003] 연락처 요청 때 이 문제의 통과 풀이 행만 쓰기 잠금을 걸고 읽는다.
    // 같은 풀이에 동시에 들어온 요청이 줄을 서서, 연락처 요청 행이 하나만 생기고 재요청도 한 번만 반영된다.
    // 문제 행까지 잠그지 않도록 problem을 join fetch하지 않는다(problemId 조건은 풀이의 외래 키로 비교한다).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Submission s
            where s.submissionId = :submissionId
              and s.problem.problemId = :problemId
              and s.status = com.slop.orot.domain.submission.entity.SubmissionStatus.PASSED
            """)
    Optional<Submission> findPassedByIdAndProblemIdForUpdate(@Param("submissionId") Long submissionId,
                                                             @Param("problemId") Long problemId);

    // [EVAL] 기업용 합격 풀이 목록. 제출 순으로 돌려준다.
    List<Submission> findByProblemProblemIdAndStatusOrderBySubmittedAtAsc(Long problemId, SubmissionStatus status);

    // [EVAL] 기업용 평가 상세. 이 문제의 합격 풀이만 찾는다.
    Optional<Submission> findBySubmissionIdAndProblemProblemIdAndStatus(Long submissionId, Long problemId,
                                                                        SubmissionStatus status);

    // 기업 문제 목록의 참여자 수. 제출한 풀이(제출 이후 상태)만 센다. 작성 중·취소·기한 만료는 제외한다.
    @Query("""
            select s.problem.problemId as problemId, count(s) as participantCount
            from Submission s
            where s.problem.problemId in :problemIds
              and s.status in :statuses
            group by s.problem.problemId
            """)
    List<ParticipantCount> countParticipants(@Param("problemIds") Collection<Long> problemIds,
                                             @Param("statuses") Collection<SubmissionStatus> statuses);

    interface ParticipantCount {
        Long getProblemId();

        long getParticipantCount();
    }
}
