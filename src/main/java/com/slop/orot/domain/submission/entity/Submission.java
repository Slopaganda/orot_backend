package com.slop.orot.domain.submission.entity;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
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
    // 응답 DTO의 expired도 이 메서드로 계산한다.
    public boolean isDeadlinePassed(LocalDateTime now) {
        return !now.isBefore(this.deadlineAt);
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

    // [SUB-005] 취소한 공개 문제에 다시 도전. UNIQUE(problem_id, user_id) 때문에 새 행 대신 이 행을 초기화한다.
    // 익명 번호도 지워서, 다시 제출하면 새 번호가 생긴다(USER-002).
    public void restart(LocalDateTime deadlineAt) {
        if (this.status != SubmissionStatus.CANCELED) {
            throw new IllegalStateException("취소한 풀이만 다시 시작할 수 있습니다.");
        }
        this.deadlineAt = deadlineAt;
        this.content = null;
        this.aiUsage = null;
        this.anonymousNo = null;
        this.submittedAt = null;
        this.status = SubmissionStatus.DRAFT;
    }

    // [USER-002] 제출할 때 익명 번호를 붙인다. 번호는 AnonymousNoGenerator.issueTo()로 만든다.
    public void assignAnonymousNo(String anonymousNo) {
        if (anonymousNo == null || anonymousNo.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        this.anonymousNo = anonymousNo;
    }
}
