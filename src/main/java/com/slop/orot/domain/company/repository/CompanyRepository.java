package com.slop.orot.domain.company.repository;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    boolean existsByBusinessNumber(String businessNumber);
    Optional<Company> findByMember_MemberId(Long memberId);

    // 내 기업을 잠그고 조회한다. 저장과 승인·반려가 겹쳐 인증 상태가 덮어써지는 것을 막는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Company c where c.member.memberId = :memberId")
    Optional<Company> findByMemberIdForUpdate(@Param("memberId") Long memberId);

    // 관리자 목록용. 담당자 이메일과 신청 시각ㄱ을 읽으므로 회원을 함께 가져와 N+1을 막음
    @Query("""
            select c from Company c join fetch c.member m
            where c.processStatus = :status
            order by m.updatedAt desc, c.companyId desc
            """)
    List<Company> findAllByProcessStatusWithMember(@Param("status") CompanyStatus status);

    // 관리자 승인,반려용. 기업 행만 잠가서 같은 기업을 동시에 처리하거나 기업의 저장과 겹쳐도 덮어쓰지 않게 한다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Company c where c.companyId = :companyId")
    Optional<Company> findByIdForUpdate(@Param("companyId") Long companyId);
}
