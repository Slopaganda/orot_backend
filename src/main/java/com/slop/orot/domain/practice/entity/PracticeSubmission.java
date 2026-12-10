package com.slop.orot.domain.practice.entity;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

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

    // 답안(Markdown)
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PracticeSubmissionStatus status;

    // 0~100, 항목 점수의 합. 평가 전 null
    private Integer totalScore;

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

    // 채점 결과를 기록한다. 통과 여부는 총점이 문제의 통과 기준 점수 이상인지로 정한다
    public void completeEvaluation(int totalScore, String summary, LocalDateTime evaluatedAt) {
        validateNotDone();
        this.totalScore = totalScore;
        this.summary = summary;
        this.passed = totalScore >= practiceProblem.getPassScore();
        this.evaluatedAt = evaluatedAt;
        this.status = PracticeSubmissionStatus.DONE;
    }

    // 채점 실패로 기록한다. 답안은 그대로 두어 다시 채점할 수 있다
    public void failEvaluation() {
        validateNotDone();
        this.status = PracticeSubmissionStatus.FAILED;
    }

    // 채점에 실패한 풀이를 다시 평가 중으로 되돌린다. 답안은 바꾸지 않는다
    public void retryEvaluation() {
        if (this.status != PracticeSubmissionStatus.FAILED) {
            throw new IllegalStateException("채점에 실패한 풀이만 다시 채점할 수 있습니다.");
        }

        this.status = PracticeSubmissionStatus.EVALUATING;
    }

    // 실패한 풀이는 다시 채점할 수 있지만, 끝난 채점 결과는 덮어쓰지 않는다
    private void validateNotDone() {
        if (this.status == PracticeSubmissionStatus.DONE) {
            throw new IllegalStateException("이미 채점이 끝난 풀이입니다.");
        }
    }
}
