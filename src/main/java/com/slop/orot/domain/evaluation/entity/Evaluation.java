package com.slop.orot.domain.evaluation.entity;

import com.slop.orot.domain.evaluation.support.EvaluationRetryPolicy;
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

    // 관리자가 재시도한 평가인지. true면 자동 재시도를 하지 않는다.
    @Column(nullable = false)
    private boolean requeued;

    private LocalDateTime evaluatedAt;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    private Evaluation(Submission submission) {
        this.submission = submission;
        this.status = EvaluationStatus.PENDING;
        this.retryCount = 0;
        this.requeued = false;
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

    // LLM 호출 실패를 센다. 이번 묶음의 시도를 다 썼으면 FAILED로 멈추고, 아니면 PENDING으로 남겨 다음 차례에 다시 시도한다.
    // 멈춘 시각은 evaluatedAt에 남긴다. 자동 재시도는 이 시각부터 기다린다.
    public void recordFailure(EvaluationRetryPolicy retryPolicy, LocalDateTime now) {
        this.retryCount++;
        if (retryPolicy.isExhausted(this.retryCount, this.requeued)) {
            this.status = EvaluationStatus.FAILED;
            this.evaluatedAt = now;
        }
    }

    // 자동 재시도. 누적 실패 횟수로 다음 묶음을 알 수 있게 횟수는 그대로 둔다.
    public void requeue() {
        this.status = EvaluationStatus.PENDING;
        this.evaluatedAt = null;
    }

    /**
     * [ADMIN-002] 관리자 재시도. 정해진 횟수만 다시 시도하고 멈춘다.
     * 시도 횟수를 0으로 되돌리고 자동 재시도는 다시 돌지 않게 한다.
     */
    public void requeueByAdmin() {
        this.status = EvaluationStatus.PENDING;
        this.evaluatedAt = null;
        this.retryCount = 0;
        this.requeued = true;
    }

    /**
     * @return 평가가 실패(FAILED) 상태이면 true
     */
    public boolean isFailed() {
        return this.status == EvaluationStatus.FAILED;
    }

    public boolean isPending() {
        return this.status == EvaluationStatus.PENDING;
    }
}
