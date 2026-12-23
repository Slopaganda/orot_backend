package com.slop.orot.domain.statistics.repository;

import com.slop.orot.domain.statistics.entity.CompetencyHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CompetencyHistoryRepository extends JpaRepository<CompetencyHistory, Long> {

    List<CompetencyHistory> findAllByCompetency_CompetencyIdOrderByCreatedAtAscHistoryIdAsc(Long competencyId);

    // 기준 시각을 포함해 가장 최근 이력을 읽는다. 같은 시각이면 나중에 저장된 이력을 선택한다.
    Optional<CompetencyHistory> findFirstByCompetency_CompetencyIdAndCreatedAtLessThanEqualOrderByCreatedAtDescHistoryIdDesc(
            Long competencyId, LocalDateTime createdAt);
}
