package com.slop.orot.domain.evaluation.entity;

import com.slop.orot.domain.submission.entity.Submission;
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

    @Column(columnDefinition = "TEXT")
    private String summary;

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
}
