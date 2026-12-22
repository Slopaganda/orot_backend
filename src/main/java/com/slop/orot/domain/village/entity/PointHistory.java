package com.slop.orot.domain.village.entity;

import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_point_history",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "practice_problem_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PointHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long pointHistoryId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 통과한 연습 문제. 같은 문제로는 한 번만 받는다
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_problem_id", nullable = false)
    private PracticeProblem practiceProblem;

    @Column(nullable = false)
    private int point;

    @Column(nullable = false, updatable = false, insertable = false)
    private LocalDateTime createdAt;

    @Builder
    private PointHistory(User user, PracticeProblem practiceProblem, int point) {
        this.user = user;
        this.practiceProblem = practiceProblem;
        this.point = point;
    }
}
