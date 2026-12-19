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

    // 자동 재시도로 한 번 더 PENDING이 된 적이 있는지. 재시도는 한 번만 한다.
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

    // LLM 호출 실패를 센다. 누적 실패가 한도(재시도 전 maxRetries, 재시도 뒤 2배)에 닿으면 FAILED, 아니면 PENDING으로 남긴다.
    // 끝난 시각은 evaluatedAt에 남긴다. 설정값이 바뀌어도 한도 이상이면 FAILED가 되도록 ==가 아닌 >=로 비교한다.
    public void recordFailure(int maxRetries, LocalDateTime now) {
        this.retryCount++;
        if (this.retryCount >= maxRetries * (this.requeued ? 2 : 1)) {
            this.status = EvaluationStatus.FAILED;
            this.evaluatedAt = now;
        }
    }

    // 아직 재시도하지 않은 FAILED 평가만 한 번 더 PENDING으로 돌린다. 판단은 설정값이 아닌 requeued 값으로 한다.
    public boolean canRequeue() {
        return this.status == EvaluationStatus.FAILED && !this.requeued;
    }

    public void requeue() {
        this.status = EvaluationStatus.PENDING;
        this.evaluatedAt = null;
        this.requeued = true;
    }

    /**
     * [ADMIN-002] 관리자 재시도. 자동 재시도 여부와 상관없이 처음부터 다시 시도하도록 되돌린다.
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
