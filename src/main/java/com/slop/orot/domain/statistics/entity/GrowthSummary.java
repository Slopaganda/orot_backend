package com.slop.orot.domain.statistics.entity;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_growth_summary")
@EntityListeners(AuditingEntityListener.class)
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

    // 최초 저장 때는 감사 기능으로 기록하고, 재분석 성공 때는 마지막 분석 시각으로 갱신한다.
    @CreatedDate
    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Builder
    private GrowthSummary(User user, String summary, int evaluatedCount) {
        this.user = user;
        this.summary = summary;
        this.evaluatedCount = evaluatedCount;
    }

    // 재분석에 성공한 결과만 넘긴다. 실패했을 때는 기존 요약과 시각을 유지한다.
    public void updateSummary(String summary, int evaluatedCount, LocalDateTime now) {
        this.summary = summary;
        this.evaluatedCount = evaluatedCount;
        this.createdAt = now;
    }
}
