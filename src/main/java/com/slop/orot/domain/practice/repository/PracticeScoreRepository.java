package com.slop.orot.domain.practice.repository;

import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PracticeScoreRepository extends JpaRepository<PracticeScore, Long> {

    /**
     * 풀이의 항목별 채점 결과 조회
     * 응답에 평가 기준의 문장과 배점이 필요해서 평가 기준을 함께 읽어 온다.
     *
     * @param practiceSubmission 채점 결과를 볼 풀이
     * @return 평가 기준 ID 순서의 채점 결과 목록, 채점 전이면 빈 목록
     * */
    @Query("""
            select ps
            from PracticeScore ps
            join fetch ps.practiceCriteria c
            where ps.practiceSubmission = :practiceSubmission
            order by c.practiceCriteriaId asc
            """)
    List<PracticeScore> findWithCriteriaBySubmission(@Param("practiceSubmission") PracticeSubmission practiceSubmission);
}
