package com.slop.orot.domain.statistics.entity;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "tbl_growth_summary")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GrowthSummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long summaryId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Min(0)
    @Column(nullable = false)
    private int evaluatedCount;

    // 통계 서비스가 한국 시간으로 기록한다. 재분석 성공 때 마지막 분석 시각으로 갱신한다.
    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Builder
    private GrowthSummary(User user, String summary, int evaluatedCount, LocalDateTime now) {
        this.user = user;
        this.summary = summary;
        this.evaluatedCount = evaluatedCount;
        this.createdAt = Objects.requireNonNull(now);
    }

    // 재분석에 성공한 결과만 넘긴다. 실패했을 때는 기존 요약과 시각을 유지한다.
    public void updateSummary(String summary, int evaluatedCount, LocalDateTime now) {
        this.summary = summary;
        this.evaluatedCount = evaluatedCount;
        this.createdAt = now;
    }
}
