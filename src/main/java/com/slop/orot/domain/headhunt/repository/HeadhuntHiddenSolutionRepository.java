package com.slop.orot.domain.headhunt.repository;

import com.slop.orot.domain.headhunt.entity.HeadhuntHiddenSolution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HeadhuntHiddenSolutionRepository extends JpaRepository<HeadhuntHiddenSolution, Long> {

    // [HEAD-007] 연습 풀이를 숨긴다. 이미 숨긴 풀이면 아무것도 하지 않는다.
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into tbl_headhunt_hidden_solution (user_id, practice_submission_id)
            values (:userId, :practiceSubmissionId)
            on conflict do nothing
            """)
    void hidePractice(@Param("userId") Long userId, @Param("practiceSubmissionId") Long practiceSubmissionId);

    // [HEAD-007] 실무 풀이를 숨긴다. 이미 숨긴 풀이면 아무것도 하지 않는다.
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into tbl_headhunt_hidden_solution (user_id, submission_id)
            values (:userId, :submissionId)
            on conflict do nothing
            """)
    void hideSubmission(@Param("userId") Long userId, @Param("submissionId") Long submissionId);

    // [HEAD-007] 이 연습 문제의 풀이를 다시 보이게 한다.
    // 숨김은 문제마다 판단하므로, 같은 문제의 다른 풀이로 숨긴 기록까지 함께 지운다.
    @Modifying
    @Query(nativeQuery = true, value = """
            delete from tbl_headhunt_hidden_solution
            where user_id = :userId
              and practice_submission_id in (
                    select practice_submission_id from tbl_practice_submission
                    where user_id = :userId and practice_problem_id = :practiceProblemId)
            """)
    void showPractice(@Param("userId") Long userId, @Param("practiceProblemId") Long practiceProblemId);

    // [HEAD-007] 이 실무 문제의 풀이를 다시 보이게 한다. 취소하고 다시 낸 풀이가 있으면 그 기록까지 함께 지운다.
    @Modifying
    @Query(nativeQuery = true, value = """
            delete from tbl_headhunt_hidden_solution
            where user_id = :userId
              and submission_id in (
                    select submission_id from tbl_submission
                    where user_id = :userId and problem_id = :problemId)
            """)
    void showSubmission(@Param("userId") Long userId, @Param("problemId") Long problemId);
}
