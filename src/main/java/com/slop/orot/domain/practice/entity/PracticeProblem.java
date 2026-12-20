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

    // 문제당 분야 1개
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

    // 안내용. 시간 제한은 없다
    @Column(nullable = false)
    private Integer estimatedMinutes;

    // 0~100, 총점이 이 점수 이상이면 통과
    @Column(nullable = false)
    private Integer passScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PracticeProblemStatus status;

    // NEEDS_CHECK가 된 이유. PUBLISHED면 null
    @Column(columnDefinition = "TEXT")
    private String checkReason;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // 출제 전 검사를 통과하면 checkReason 없이 PUBLISHED로, 걸리면 사유와 함께 NEEDS_CHECK로 만든다
    @Builder
    private PracticeProblem(Field field, Difficulty difficulty, String title, String situation,
                            String requirement, String intent, String formula,
                            Integer estimatedMinutes, Integer passScore, String checkReason) {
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

    /**
     * [ADMIN-003] 관리자가 참여자에게 보이는 글을 고친다.
     *
     * @param title 제목
     * @param situation 문제 상황
     * @param requirement 요구사항
     */
    public void edit(String title, String situation, String requirement) {
        this.title = title;
        this.situation = situation;
        this.requirement = requirement;
    }

    /**
     * [ADMIN-003] 검사를 통과한 문제를 공개하고 검수 사유를 지운다.
     */
    public void publish() {
        this.status = PracticeProblemStatus.PUBLISHED;
        this.checkReason = null;
    }

    /**
     * [ADMIN-003] 검사에 걸린 문제를 확인 필요로 둔다.
     *
     * @param checkReason 검수에 걸린 사유
     */
    public void holdForCheck(String checkReason) {
        this.status = PracticeProblemStatus.NEEDS_CHECK;
        this.checkReason = checkReason;
    }
}
