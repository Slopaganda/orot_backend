package com.slop.orot.domain.statistics.repository;

import com.slop.orot.domain.statistics.entity.CompetencyHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CompetencyHistoryRepository extends JpaRepository<CompetencyHistory, Long> {

    List<CompetencyHistory> findAllByCompetency_CompetencyIdOrderByCreatedAtAscHistoryIdAsc(Long competencyId);

    // 기준 시각을 포함해 가장 최근 이력을 읽는다. 같은 시각이면 나중에 저장된 이력을 선택한다.
    Optional<CompetencyHistory> findFirstByCompetency_CompetencyIdAndCreatedAtLessThanEqualOrderByCreatedAtDescHistoryIdDesc(
            Long competencyId, LocalDateTime createdAt);

    // 분야별 기준 시각 이하 최신 한 건. 같은 시각의 이력은 ID로 순서를 확정한다.
    @Query("""
            select new com.slop.orot.domain.statistics.repository.CompetencyHistoryData(
                h.competency.field.fieldId, h.historyId, h.proficiencyScore, h.interestScore, h.createdAt)
            from CompetencyHistory h
            where h.competency.user.userId = :userId and h.createdAt <= :at
              and not exists (
                select later.historyId from CompetencyHistory later
                where later.competency = h.competency and later.createdAt <= :at
                  and (later.createdAt > h.createdAt
                       or (later.createdAt = h.createdAt and later.historyId > h.historyId))
              )
            order by h.competency.field.fieldId
            """)
    List<CompetencyHistoryData> findLatestByUserIdAt(@Param("userId") Long userId, @Param("at") LocalDateTime at);

    @Query("""
            select new com.slop.orot.domain.statistics.repository.CompetencyHistoryData(
                h.competency.field.fieldId, h.historyId, h.proficiencyScore, h.interestScore, h.createdAt)
            from CompetencyHistory h
            where h.competency.user.userId = :userId
              and h.createdAt > :from and h.createdAt <= :to
            order by h.createdAt, h.historyId
            """)
    List<CompetencyHistoryData> findChangesByUserIdBetween(@Param("userId") Long userId,
                                                         @Param("from") LocalDateTime from,
                                                         @Param("to") LocalDateTime to);
}
