package com.slop.orot.domain.submission.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(
        name = "tbl_submission_file",
        indexes = @Index(name = "idx_submission_file_submission_id", columnList = "submission_id")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SubmissionFile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long submissionFileId;

    @ManyToOne(fetch = FetchType.LAZY, optional  =false)
    @JoinColumn(name="submission_id", nullable = false)
    private Submission submission;

    @Column(length = 255, nullable = false)
    private String originalName;

    @Column(length = 500, nullable = false, unique = true)
    private String storedPath;

    @Column(length = 100)
    private String contentType;

    @Column(nullable = false)
    private Long fileSize;

    @Builder
    private SubmissionFile(Submission submission, String originalName,
                           String storedPath, String contentType, Long fileSize) {
        this.submission = submission;
        this.originalName = originalName;
        this.storedPath = storedPath;
        this.contentType = contentType;
        this.fileSize = fileSize;
    }

}
