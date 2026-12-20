package com.slop.orot.domain.problem.repository;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

    // 본인 기업의 문제를 잠그고 조회한다. 같은 문제를 수정·게시하려는 다른 요청은 이 트랜잭션이 끝날 때까지 기다린다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Problem p where p.problemId = :problemId and p.company.companyId = :companyId")
    Optional<Problem> findByIdForUpdate(@Param("problemId") Long problemId, @Param("companyId") Long companyId);

    // 마감 시각이 지난 문제를 잠그고 조회한다. 자동 마감에 쓰며, 상태는 OPEN을 넘긴다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Problem p where p.status = :status and p.deadlineAt <= :now")
    List<Problem> findExpiredForUpdate(@Param("status") ProblemStatus status, @Param("now") LocalDateTime now);

    // 참여자용 상세 조회. 열람할 수 있는 상태의 문제만, 기업까지 한 번에 가져온다.
    @Query("select p from Problem p join fetch p.company where p.problemId = :problemId and p.status in :statuses")
    Optional<Problem> findViewableById(@Param("problemId") Long problemId, @Param("statuses") Collection<ProblemStatus> statuses);

    // 참여자용 목록 조회. 상태, 분야, 검색어, 풀이 방식으로 거르고 기업까지 한 번에 가져온다.
    @Query(value = """
            select p from Problem p join fetch p.company c
            where p.status = :status
              and (:fieldName = '' or exists (
                    select 1 from ProblemField pf
                    where pf.problem = p and pf.field.fieldName = :fieldName))
              and (lower(p.title) like :pattern escape '!'
                   or lower(c.companyName) like :pattern escape '!'
                   or exists (select 1 from p.tags t where lower(t) like :pattern escape '!'))
              and ((:includePublic = true and p.timeLimitMinutes is null)
                   or (:includePrivate = true and p.timeLimitMinutes is not null))
              and (:bookmarkedOnly = false or exists (
                    select 1 from ProblemBookmark b
                    where b.problem = p and b.user.userId = :userId))
            """,
            countQuery = """
            select count(p) from Problem p join p.company c
            where p.status = :status
              and (:fieldName = '' or exists (
                    select 1 from ProblemField pf
                    where pf.problem = p and pf.field.fieldName = :fieldName))
              and (lower(p.title) like :pattern escape '!'
                   or lower(c.companyName) like :pattern escape '!'
                   or exists (select 1 from p.tags t where lower(t) like :pattern escape '!'))
              and ((:includePublic = true and p.timeLimitMinutes is null)
                   or (:includePrivate = true and p.timeLimitMinutes is not null))
              and (:bookmarkedOnly = false or exists (
                    select 1 from ProblemBookmark b
                    where b.problem = p and b.user.userId = :userId))
            """)
    Page<Problem> search(@Param("status") ProblemStatus status,
                         @Param("fieldName") String fieldName,
                         @Param("pattern") String pattern,
                         @Param("includePublic") boolean includePublic,
                         @Param("includePrivate") boolean includePrivate,
                         @Param("bookmarkedOnly") boolean bookmarkedOnly,
                         @Param("userId") Long userId,
                         Pageable pageable);

    // 기업의 출제 문제 목록. 본인 기업의 문제를 상태로 거르고, 제목 검색어와 분야로 더 거른다.
    @Query(value = """
            select p from Problem p
            where p.company.companyId = :companyId
              and p.status = :status
              and lower(p.title) like :pattern escape '!'
              and (:fieldName = '' or exists (
                    select 1 from ProblemField pf
                    where pf.problem = p and pf.field.fieldName = :fieldName))
            """,
            countQuery = """
            select count(p) from Problem p
            where p.company.companyId = :companyId
              and p.status = :status
              and lower(p.title) like :pattern escape '!'
              and (:fieldName = '' or exists (
                    select 1 from ProblemField pf
                    where pf.problem = p and pf.field.fieldName = :fieldName))
            """)
    Page<Problem> searchMine(@Param("companyId") Long companyId,
                             @Param("status") ProblemStatus status,
                             @Param("pattern") String pattern,
                             @Param("fieldName") String fieldName,
                             Pageable pageable);

    /**
     * 관리자용 문제 목록. 상태와 검색어(문제 ID, 기업명)로 거르고 기업까지 한 번에 가져온다.
     *
     * @param statuses 포함할 문제 상태
     * @param pattern  소문자 LIKE 패턴, 이스케이프 문자는 !
     * @param pageable 페이지와 정렬
     * @return 조건에 맞는 문제
     */
    @Query(value = """
            select p from Problem p join fetch p.company c
            where p.status in :statuses
              and (cast(p.problemId as string) like :pattern escape '!'
                   or lower(c.companyName) like :pattern escape '!')
            """,
            countQuery = """
            select count(p) from Problem p join p.company c
            where p.status in :statuses
              and (cast(p.problemId as string) like :pattern escape '!'
                   or lower(c.companyName) like :pattern escape '!')
            """)
    Page<Problem> searchForAdmin(@Param("statuses") Collection<ProblemStatus> statuses,
                                 @Param("pattern") String pattern,
                                 Pageable pageable);

    /**
     * 관리자가 처리할 문제를 잠그고 조회한다. 자동 마감이나 다른 관리자 요청과 겹치지 않게 한다.
     *
     * @param problemId 문제 ID
     * @return 문제, 없으면 빈 Optional
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Problem p where p.problemId = :problemId")
    Optional<Problem> findByIdForAdminUpdate(@Param("problemId") Long problemId);
}
