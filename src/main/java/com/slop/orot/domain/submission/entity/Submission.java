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

    // [USER-002] 제출할 때 익명 번호를 붙인다. 번호는 AnonymousNoGenerator.issueTo()로 만든다.
    public void assignAnonymousNo(String anonymousNo) {
        if (anonymousNo == null || anonymousNo.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        this.anonymousNo = anonymousNo;
    }
}
