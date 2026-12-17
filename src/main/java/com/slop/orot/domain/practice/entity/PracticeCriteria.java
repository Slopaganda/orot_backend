package com.slop.orot.domain.practice.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Getter
@Entity
@Table(name = "tbl_practice_criteria")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PracticeCriteria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long practiceCriteriaId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_problem_id", nullable = false)
    private PracticeProblem practiceProblem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CriteriaType itemType;

    // 평가 기준. 참여자에게 공개한다
    @Column(nullable = false, columnDefinition = "TEXT")
    private String item;

    // FIND 항목의 정답 값 하나. 비공개, JUDGE면 null
    @Column(length = 200)
    private String expectedValue;

    // JUDGE 항목의 채점 조건 2~5개. 배열 순서가 조건 번호다. 비공개, FIND면 null
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> conditions;

    // 1~100, 한 문제 합계 100점
    @Column(nullable = false)
    private Integer maxScore;

    @Builder
    private PracticeCriteria(PracticeProblem practiceProblem, CriteriaType itemType, String item,
                             String expectedValue, List<String> conditions, Integer maxScore) {
        this.practiceProblem = practiceProblem;
        this.itemType = itemType;
        this.item = item;
        this.expectedValue = expectedValue;
        this.conditions = conditions == null ? null : List.copyOf(conditions);
        this.maxScore = maxScore;
    }
}
