package com.slop.orot.domain.submission.entity;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "tbl_submission")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Submission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long submissionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id", nullable = false)
    private Problem problem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(length = 20)
    private String anonymousNo;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(columnDefinition = "TEXT")
    private String aiUsage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubmissionStatus status;

    @Column(nullable = false)
    private LocalDateTime deadlineAt;

    private LocalDateTime submittedAt;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    private Submission(Problem problem, User user, LocalDateTime deadlineAt) {
        this.problem = problem;
        this.user = user;
        this.deadlineAt = deadlineAt;
        this.status = SubmissionStatus.DRAFT;
    }

    // 마감 시각이 지났는지. 마감 시각과 같은 순간부터 마감으로 본다(참여하기의 문제 마감 판정과 같은 기준).
    public boolean isDeadlinePassed(LocalDateTime now) {
        return !now.isBefore(this.deadlineAt);
    }

    // 제출하지 못하고 마감이 지난 풀이인지. 응답 DTO의 expired를 이 메서드로 계산한다.
    // 만료 처리는 1분마다 돌기 때문에, 아직 DRAFT여도 마감이 지났으면 만료로 본다.
    public boolean isExpired(LocalDateTime now) {
        return this.status == SubmissionStatus.EXPIRED
                || (this.status == SubmissionStatus.DRAFT && isDeadlinePassed(now));
    }

    // [SUB-001] 임시 저장. 내용이 같아도 저장 시각(savedAt)이 바뀌도록 수정 시각을 직접 갱신한다.
    public void saveDraft(String content, String aiUsage) {
        this.content = content;
        this.aiUsage = aiUsage;
        this.updatedAt = LocalDateTime.now();
    }

    // [SUB-002] 제출. 제출마다 새로 만든 익명 번호(USER-002)를 기록한다.
    public void submit(String content, String aiUsage, String anonymousNo, LocalDateTime now) {
        this.content = content;
        this.aiUsage = aiUsage;
        this.anonymousNo = anonymousNo;
        this.status = SubmissionStatus.SUBMITTED;
        this.submittedAt = now;
    }

    // [SUB-005] 제출 취소
    public void cancel() {
        this.status = SubmissionStatus.CANCELED;
    }

    // [EVAL-001] 문제 마감 뒤 평가 대기열에 올린다.
    public void startEvaluation() {
        if (this.status != SubmissionStatus.SUBMITTED) {
            throw new IllegalStateException("제출한 풀이만 평가할 수 있습니다.");
        }
        this.status = SubmissionStatus.EVALUATING;
    }

    // [EVAL-002, 004] 평가 결과를 반영한다. 부적합·불합격은 FAILED, 합격은 PASSED.
    public void finishEvaluation(boolean passed) {
        if (this.status != SubmissionStatus.EVALUATING) {
            throw new IllegalStateException("평가 중인 풀이만 결과를 반영할 수 있습니다.");
        }
        this.status = passed ? SubmissionStatus.PASSED : SubmissionStatus.FAILED;
    }
}
