package com.slop.orot.domain.headhunt.entity;

import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 구직자가 기업에 숨긴 풀이. 실무 풀이와 연습 풀이 중 하나만 있다
// 두 번 숨겨도 한 행만 남도록 저장은 HeadhuntHiddenSolutionRepository의 insert로만 한다
@Entity
@Table(name = "tbl_headhunt_hidden_solution")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HeadhuntHiddenSolution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long hiddenId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submission_id", unique = true)
    private Submission submission;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "practice_submission_id", unique = true)
    private PracticeSubmission practiceSubmission;
}
