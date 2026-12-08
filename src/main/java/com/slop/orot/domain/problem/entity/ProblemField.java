package com.slop.orot.domain.problem.entity;

import com.slop.orot.domain.field.entity.Field;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tbl_problem_field",
        uniqueConstraints = @UniqueConstraint(columnNames = {"problem_id", "field_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProblemField {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long problemFieldId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id", nullable = false)
    private Problem problem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "field_id", nullable = false)
    private Field field;

    @Builder
    private ProblemField(Problem problem, Field field) {
        this.problem = problem;
        this.field = field;
    }
}
