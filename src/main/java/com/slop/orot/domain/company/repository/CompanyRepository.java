package com.slop.orot.domain.company.repository;

import com.slop.orot.domain.company.entity.Company;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    boolean existsByBusinessNumber(String businessNumber);
    Optional<Company> findByMember_MemberId(Long memberId);

    // 내 기업을 잠그고 조회한다. 저장과 승인·반려가 겹쳐 인증 상태가 덮어써지는 것을 막는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Company c where c.member.memberId = :memberId")
    Optional<Company> findByMemberIdForUpdate(@Param("memberId") Long memberId);
}
