package com.slop.orot.domain.practice.entity;

import com.slop.orot.domain.field.entity.Field;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "tbl_practice_problem")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PracticeProblem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long practiceProblemId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "field_id", nullable = false)
    private Field field;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String situation;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String requirement;

    // 출제 의도. 참여자에게 보여 주지 않는다
    @Column(nullable = false, columnDefinition = "TEXT")
    private String intent;

    // 자료 속 숫자 관계 계산식, 한 줄에 하나
    @Column(nullable = false, columnDefinition = "TEXT")
    private String formula;

    private Integer estimatedMinutes;

    @Column(nullable = false, precision = 3, scale = 1)
    private BigDecimal passScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PracticeProblemStatus status;

    // NEEDS_CHECK 사유. PUBLISHED면 null
    @Column(columnDefinition = "TEXT")
    private String checkReason;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // 검수(PRAC-002)를 통과하면 checkReason 없이, 실패하면 사유와 함께 만든다
    @Builder
    private PracticeProblem(Field field, Difficulty difficulty, String title, String situation,
                            String requirement, String intent, String formula,
                            Integer estimatedMinutes, BigDecimal passScore, String checkReason) {
        this.field = field;
        this.difficulty = difficulty;
        this.title = title;
        this.situation = situation;
        this.requirement = requirement;
        this.intent = intent;
        this.formula = formula;
        this.estimatedMinutes = estimatedMinutes;
        this.passScore = passScore;
        this.checkReason = checkReason;
        this.status = checkReason == null
                ? PracticeProblemStatus.PUBLISHED
                : PracticeProblemStatus.NEEDS_CHECK;
    }
}
