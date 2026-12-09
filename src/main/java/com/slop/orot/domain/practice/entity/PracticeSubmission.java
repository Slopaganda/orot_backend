package com.slop.orot.domain.practice.entity;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "tbl_practice_submission")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PracticeSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long practiceSubmissionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_problem_id", nullable = false)
    private PracticeProblem practiceProblem;

    // 다시 풀기 때는 새 행을 만든다
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PracticeSubmissionStatus status;

    // 채점 완료 전에는 null
    @Column(precision = 3, scale = 1)
    private BigDecimal totalScore;

    @Column(columnDefinition = "TEXT")
    private String summary;

    private Boolean passed;

    private LocalDateTime evaluatedAt;

    // 제출 시각
    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    private PracticeSubmission(PracticeProblem practiceProblem, User user, String content) {
        this.practiceProblem = practiceProblem;
        this.user = user;
        this.content = content;
        this.status = PracticeSubmissionStatus.EVALUATING;
    }
}
