package com.slop.orot.domain.practice.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Verdict verdict;

    @Column(nullable = false, precision = 3, scale = 1)
    private BigDecimal score;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    // 점수는 LLM이 아니라 코드가 계산한다: 판정 값 × 항목 배점
    @Builder
    private PracticeScore(PracticeSubmission practiceSubmission, PracticeCriteria practiceCriteria,
                          Verdict verdict, String reason) {
        // DB는 풀이와 평가 기준이 같은 문제에 속하는지 확인하지 않는다
        if (!isSameProblem(practiceSubmission.getPracticeProblem(), practiceCriteria.getPracticeProblem())) {
            throw new IllegalArgumentException("풀이한 문제의 평가 기준으로만 채점할 수 있습니다.");
        }
        this.practiceSubmission = practiceSubmission;
        this.practiceCriteria = practiceCriteria;
        this.verdict = verdict;
        this.reason = reason;
        this.score = verdict.getFactor().multiply(BigDecimal.valueOf(practiceCriteria.getMaxScore()));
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
