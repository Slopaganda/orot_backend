package com.slop.orot.domain.problem.repository;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.problem.entity.Problem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

    // 로그인한 회원의 기업 조회 (CompanyRepository에 메서드가 생기면 옮긴다)
    @Query("select c from Company c where c.member.memberId = :memberId")
    Optional<Company> findCompanyByMemberId(@Param("memberId") Long memberId);
}
