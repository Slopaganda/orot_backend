package com.slop.orot.domain.problem.repository;

import com.slop.orot.domain.problem.entity.Problem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

    // 본인 기업의 문제 행에만 쓰기 잠금을 걸어, 트랜잭션이 끝날 때까지 다른 수정·게시는 기다린다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Problem p where p.problemId = :problemId and p.company.companyId = :companyId")
    Optional<Problem> findByIdForUpdate(@Param("problemId") Long problemId, @Param("companyId") Long companyId);
}
