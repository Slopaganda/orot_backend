package com.slop.orot.domain.practice.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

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
    @Column(nullable = false, length = 10)
    private CriteriaType itemType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String item;

    // FIND 항목의 핵심 값. 참여자에게 보여 주지 않는다. JUDGE면 null
    @Column(length = 200)
    private String expectedValue;

    @Column(nullable = false)
    private Integer maxScore;

    @Builder
    private PracticeCriteria(PracticeProblem practiceProblem, CriteriaType itemType, String item,
                             String expectedValue, Integer maxScore) {
        this.practiceProblem = practiceProblem;
        this.itemType = itemType;
        this.item = item;
        this.expectedValue = expectedValue;
        this.maxScore = maxScore;
    }
}
