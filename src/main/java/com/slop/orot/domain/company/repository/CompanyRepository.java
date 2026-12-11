package com.slop.orot.domain.company.repository;

import com.slop.orot.domain.company.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    boolean existsByBusinessNumber(String businessNumber);
    Optional<Company> findByMember_MemberId(Long memberId);
}
