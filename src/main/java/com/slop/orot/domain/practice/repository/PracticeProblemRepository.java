package com.slop.orot.domain.practice.repository;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PracticeProblemRepository extends JpaRepository<PracticeProblem, Long> {

    /**
     * 분야와 난이도에 맞는 공개 문제 ID 조회
     * 하나만 뽑아 쓸 것이라 본문은 읽지 않고 ID만 가져온다.
     *
     * @param fieldId 분야 ID
     * @param difficulty 난이도
     * @return 공개(PUBLISHED) 문제의 ID 목록, 없으면 빈 목록
     * */
    @Query("""
            select p.practiceProblemId
            from PracticeProblem p
            where p.field.fieldId = :fieldId
              and p.difficulty = :difficulty
              and p.status = com.slop.orot.domain.practice.entity.PracticeProblemStatus.PUBLISHED
            """)
    List<Long> findPublishedIds(@Param("fieldId") Long fieldId,
                                @Param("difficulty") Difficulty difficulty);

    /**
     * 분야와 난이도에 맞는 공개 문제 중 참여자가 아직 풀지 않은 문제 ID 조회
     * 평가 중이거나 평가가 끝난 풀이가 있으면 푼 문제로 본다.
     * 채점에 실패한(FAILED) 풀이는 결과를 받지 못했으므로 푼 것으로 치지 않는다.
     *
     * @param fieldId 분야 ID
     * @param difficulty 난이도
     * @param userId 참여자 ID
     * @return 아직 풀지 않은 공개(PUBLISHED) 문제의 ID 목록, 없으면 빈 목록
     * */
    @Query("""
            select p.practiceProblemId
            from PracticeProblem p
            where p.field.fieldId = :fieldId
              and p.difficulty = :difficulty
              and p.status = com.slop.orot.domain.practice.entity.PracticeProblemStatus.PUBLISHED
              and not exists (
                  select 1
                  from PracticeSubmission s
                  where s.practiceProblem = p
                    and s.user.userId = :userId
                    and s.status <> com.slop.orot.domain.practice.entity.PracticeSubmissionStatus.FAILED
              )
            """)
    List<Long> findUnsolvedPublishedIds(@Param("fieldId") Long fieldId,
                                        @Param("difficulty") Difficulty difficulty,
                                        @Param("userId") Long userId);

    /**
     * 공개 문제 단건 조회
     * 응답에 분야 이름이 필요해서 분야를 함께 읽어 온다.
     *
     * @param practiceProblemId 조회할 연습 문제 ID
     * @return 공개(PUBLISHED) 문제, 없거나 확인 필요(NEEDS_CHECK) 상태면 빈 Optional
     * */
    @Query("""
            select p
            from PracticeProblem p
            join fetch p.field
            where p.practiceProblemId = :practiceProblemId
              and p.status = com.slop.orot.domain.practice.entity.PracticeProblemStatus.PUBLISHED
            """)
    Optional<PracticeProblem> findPublishedById(@Param("practiceProblemId") Long practiceProblemId);
}
