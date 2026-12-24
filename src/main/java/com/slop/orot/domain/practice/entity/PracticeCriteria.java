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
    private List<PracticeCondition> conditions;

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
        this.conditions = conditions == null ? null : conditions.stream().map(PracticeCondition::from).toList();
        this.maxScore = maxScore;
    }

    /**
     * 채점 조건의 문장만 순서대로 돌려준다.
     *
     * @return 조건 문장 목록. FIND 항목이면 null
     * */
    public List<String> getConditions() {
        return conditions == null ? null : conditions.stream().map(PracticeCondition::text).toList();
    }

    /**
     * 조건 하나를 왜 확인하는지 적은 설명을 돌려준다.
     *
     * @param no 조건 번호(1부터)
     * @return 확인하는 이유. 아직 쓰지 않았으면 null
     * */
    public String getConditionReason(int no) {
        return conditions.get(no - 1).reason();
    }
}
