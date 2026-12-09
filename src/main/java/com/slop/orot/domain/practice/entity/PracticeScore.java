package com.slop.orot.domain.practice.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

// 연습 풀이의 평가 항목별 채점 결과
@Getter
@Entity
@Table(name = "tbl_practice_score",
        uniqueConstraints = @UniqueConstraint(columnNames = {"practice_submission_id", "practice_criteria_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PracticeScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long practiceScoreId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_submission_id", nullable = false)
    private PracticeSubmission practiceSubmission;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_criteria_id", nullable = false)
    private PracticeCriteria practiceCriteria;

    // FIND 항목은 MET, NONE만
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Verdict verdict;

    // JUDGE는 배점 × 충족 수 ÷ 조건 수(반올림), FIND는 배점 또는 0. 서버 코드가 계산한다
    @Column(nullable = false)
    private Integer score;

    // JUDGE 항목의 조건별 결과. 평가 기준 conditions와 개수·순서가 같다. FIND면 null
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<ConditionCheck> checks;

    // 판정 근거. 참여자에게 공개한다
    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Builder
    private PracticeScore(PracticeSubmission practiceSubmission, PracticeCriteria practiceCriteria,
                          Verdict verdict, Integer score, List<ConditionCheck> checks, String reason) {
        // DB는 풀이와 평가 기준이 같은 문제에 속하는지 확인하지 않는다
        if (!isSameProblem(practiceSubmission.getPracticeProblem(), practiceCriteria.getPracticeProblem())) {
            throw new IllegalArgumentException("풀이한 문제의 평가 기준으로만 채점할 수 있습니다.");
        }
        this.practiceSubmission = practiceSubmission;
        this.practiceCriteria = practiceCriteria;
        this.verdict = verdict;
        this.score = score;
        this.checks = checks == null ? null : List.copyOf(checks);
        this.reason = reason;
    }

    // 저장 전 객체는 id가 없어 같은 인스턴스인지로 비교한다
    private static boolean isSameProblem(PracticeProblem a, PracticeProblem b) {
        if (a == b) {
            return true;
        }
        return a != null && b != null
                && a.getPracticeProblemId() != null
                && a.getPracticeProblemId().equals(b.getPracticeProblemId());
    }
}
