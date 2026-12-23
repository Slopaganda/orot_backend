package com.slop.orot.domain.statistics.repository;

import com.slop.orot.domain.statistics.entity.GrowthSummary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GrowthSummaryRepository extends JpaRepository<GrowthSummary, Long> {

    Optional<GrowthSummary> findByUser_UserId(Long userId);
}
