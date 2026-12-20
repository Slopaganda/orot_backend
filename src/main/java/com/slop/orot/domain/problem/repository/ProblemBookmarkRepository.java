package com.slop.orot.domain.problem.repository;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemBookmark;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ProblemBookmarkRepository extends JpaRepository<ProblemBookmark, Long> {

    // 관심 문제로 담는다. 이미 담았거나 동시에 두 번 요청돼도 오류 없이 한 번만 담긴다.
    @Modifying
    @Query(value = """
            insert into tbl_problem_bookmark (user_id, problem_id)
            values (:userId, :problemId)
            on conflict (user_id, problem_id) do nothing
            """, nativeQuery = true)
    void addIfAbsent(@Param("userId") Long userId, @Param("problemId") Long problemId);

    // 관심 문제에서 뺀다. 담지 않은 문제여도 오류 없이 넘어간다.
    @Modifying
    @Query("delete from ProblemBookmark b where b.user.userId = :userId and b.problem.problemId = :problemId")
    void deleteByUserAndProblem(@Param("userId") Long userId, @Param("problemId") Long problemId);

    // 이 참여자가 이 문제를 담았는지. 상세 조회의 bookmarked 표시에 쓴다.
    boolean existsByUserUserIdAndProblemProblemId(Long userId, Long problemId);

    // 주어진 문제들 중 이 참여자가 담은 문제의 ID만 한 번에 읽는다. 목록의 bookmarked 표시에 쓴다.
    @Query("select b.problem.problemId from ProblemBookmark b where b.user.userId = :userId and b.problem in :problems")
    List<Long> findBookmarkedProblemIds(@Param("userId") Long userId, @Param("problems") Collection<Problem> problems);

}
