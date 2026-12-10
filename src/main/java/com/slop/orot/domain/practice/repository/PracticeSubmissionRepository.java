package com.slop.orot.domain.practice.repository;

import com.slop.orot.domain.practice.entity.PracticeSubmission;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PracticeSubmissionRepository extends JpaRepository<PracticeSubmission, Long> {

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
}
