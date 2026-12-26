package com.slop.orot.domain.answerreview.entity;

import com.slop.orot.domain.submission.entity.Submission;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 기업이 자기 문제의 통과 풀이 중에서 담아 둔 관심 풀이. 풀이마다 한 행만 둔다.
 * 풀이는 문제를 낸 기업만 볼 수 있으므로 어느 기업이 담았는지는 풀이의 문제로 안다.
 * */
@Entity
@Table(name = "tbl_favorite_submission",
        uniqueConstraints = @UniqueConstraint(columnNames = "submission_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FavoriteSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long favoriteSubmissionId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false)
    private Submission submission;

    @Column(nullable = false, updatable = false, insertable = false)
    private LocalDateTime createdAt;

    @Builder
    private FavoriteSubmission(Submission submission) {
        this.submission = submission;
    }
}
