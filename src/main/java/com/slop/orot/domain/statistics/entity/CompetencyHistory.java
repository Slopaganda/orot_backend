package com.slop.orot.domain.statistics.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "tbl_competency_history",
        indexes = @Index(name = "idx_competency_history_lookup", columnList = "competency_id, created_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CompetencyHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long historyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "competency_id", nullable = false, updatable = false)
    private Competency competency;

    @Min(0)
    @Column(nullable = false, updatable = false)
    private int proficiencyScore;

    @Min(0)
    @Max(100)
    @Column(nullable = false, updatable = false)
    private int interestScore;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 최초 생성 또는 실제 점수 변경 후의 값을 남긴다. 저장한 이력은 수정하지 않는다.
    @Builder
    private CompetencyHistory(Competency competency, int proficiencyScore, int interestScore, LocalDateTime now) {
        this.competency = competency;
        this.proficiencyScore = proficiencyScore;
        this.interestScore = interestScore;
        this.createdAt = Objects.requireNonNull(now);
    }
}
