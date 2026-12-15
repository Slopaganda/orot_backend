package com.slop.orot.domain.evaluation.entity;

import com.slop.orot.domain.submission.entity.Submission;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "tbl_evaluation")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Evaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long evaluationId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false, unique = true)
    private Submission submission;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EvaluationStatus status;

    private Boolean passed;

    // 기업용 상세 요약
    @Column(columnDefinition = "TEXT")
    private String summary;

    // 참여자용 짧은 피드백. 평가 기준 문구를 담지 않는다.
    @Column(columnDefinition = "TEXT")
    private String participantFeedback;

    // 항목별 판정이나 부적합 사유를 담은 JSON 문자열
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String details;

    @Column(length = 100)
    private String modelName;

    @Column(nullable = false)
    private int retryCount;

    private LocalDateTime evaluatedAt;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    private Evaluation(Submission submission) {
        this.submission = submission;
        this.status = EvaluationStatus.PENDING;
        this.retryCount = 0;
    }

    // [EVAL-004] 평가를 마치고 결과를 기록한다. 합격 여부는 코드가 판정해서 넘긴다.
    public void complete(boolean passed, String summary, String participantFeedback,
                         String details, String modelName, LocalDateTime now) {
        this.status = EvaluationStatus.DONE;
        this.passed = passed;
        this.summary = summary;
        this.participantFeedback = participantFeedback;
        this.details = details;
        this.modelName = modelName;
        this.evaluatedAt = now;
    }

    // [EVAL-002] 1차 검토에서 평가할 수 없는 답안으로 걸렀다.
    public void invalidate(String participantFeedback, String details, String modelName, LocalDateTime now) {
        this.status = EvaluationStatus.INVALID;
        this.passed = false;
        this.participantFeedback = participantFeedback;
        this.details = details;
        this.modelName = modelName;
        this.evaluatedAt = now;
    }

    // LLM 호출 실패를 센다. 한 번에 maxRetries번 실패하면 FAILED, 아니면 PENDING으로 남아 다음 차례에 다시 평가한다.
    // 첫 FAILED 뒤 자동 재시도(requeue)로 한 번 더 maxRetries번 기회를 준다. 끝난 시각은 evaluatedAt에 남긴다.
    public void recordFailure(int maxRetries, LocalDateTime now) {
        this.retryCount++;
        if (this.retryCount % maxRetries == 0) {
            this.status = EvaluationStatus.FAILED;
            this.evaluatedAt = now;
        }
    }

    // 첫 번째로 FAILED가 된 평가만 한 번 더 PENDING으로 돌린다.
    public boolean canRequeue(int maxRetries) {
        return this.status == EvaluationStatus.FAILED && this.retryCount == maxRetries;
    }

    public void requeue() {
        this.status = EvaluationStatus.PENDING;
        this.evaluatedAt = null;
    }

    public boolean isPending() {
        return this.status == EvaluationStatus.PENDING;
    }
}
