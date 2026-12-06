package com.slop.orot.domain.company.repository;

public interface CompanyRepository {

    boolean existsByBusinessNumber(String businessNumber);
}
