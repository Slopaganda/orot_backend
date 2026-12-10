package com.slop.orot.domain.problem.repository;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.problem.entity.Problem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

    // 로그인한 회원의 기업 조회 (CompanyRepository에 메서드가 생기면 옮긴다)
    @Query("select c from Company c where c.member.memberId = :memberId")
    Optional<Company> findCompanyByMemberId(@Param("memberId") Long memberId);

    // 본인 기업의 문제 행에만 쓰기 잠금을 걸어, 트랜잭션이 끝날 때까지 다른 수정·게시는 기다린다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Problem p where p.problemId = :problemId and p.company.companyId = :companyId")
    Optional<Problem> findByIdForUpdate(@Param("problemId") Long problemId, @Param("companyId") Long companyId);
}
