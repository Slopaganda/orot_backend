package com.slop.orot.domain.problem.entity;

import com.slop.orot.domain.company.entity.Company;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.BatchSize;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Getter
@Entity
@Table(name = "tbl_problem")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Problem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long problemId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, length = 200)
    private String title;

    // 임시 저장 때는 null 가능, 게시 시 필수
    @Column(columnDefinition = "TEXT")
    private String situation;

    // 임시 저장 때는 null 가능, 게시 시 필수
    @Column(columnDefinition = "TEXT")
    private String requirement;

    // 임시 저장 때는 null 가능, 게시 시 필수
    @Column(columnDefinition = "TEXT")
    private String criteria;

    // 풀이 제한 시간(분). 없으면 공개 문제, 있으면 비공개 문제
    private Integer timeLimitMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProblemStatus status;

    @Column
    private LocalDateTime deadlineAt;

    // 실제로 게시된 시각. DRAFT 상태에서는 null
    private LocalDateTime publishedAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // AI가 추출하고 기업이 확정한 기술 키워드 (컬렉션 타입)
    // 문제마다 조회하지 않고 30개씩 묶어서 가져온다 (N+1 문제)
    @BatchSize(size = 30)
    @ElementCollection
    @CollectionTable(name = "tbl_problem_tag", joinColumns = @JoinColumn(name = "problem_id"))
    @Column(name = "tag_name", nullable = false, length = 30)
    private Set<String> tags = new HashSet<>();

    @Builder
    private Problem(Company company, String title, String situation, String requirement,
                    String criteria, LocalDateTime deadlineAt, Integer timeLimitMinutes) {
        this.company = company;
        this.title = title;
        this.situation = situation;
        this.requirement = requirement;
        this.criteria = criteria;
        this.deadlineAt = deadlineAt;
        this.timeLimitMinutes = timeLimitMinutes;
        this.status = ProblemStatus.DRAFT;
    }

    // 임시 저장 중인 문제의 내용과 태그를 통째로 바꾼다. 상태와 게시 시각은 바꾸지 않는다.
    public void update(String title, String situation, String requirement, String criteria,
                       LocalDateTime deadlineAt, Integer timeLimitMinutes, Set<String> tags) {
        this.title = title;
        this.situation = situation;
        this.requirement = requirement;
        this.criteria = criteria;
        this.deadlineAt = deadlineAt;
        this.timeLimitMinutes = timeLimitMinutes;

        // 컬렉션 객체는 그대로 두고 내용만 교체
        this.tags.clear();
        this.tags.addAll(tags);

        // ProblemField만 바뀌면 이 엔티티는 변경이 없어 UPDATE가 나가지 않는다.
        // 수정 시각을 직접 바꿔 항상 UPDATE가 나가게 한다.
        this.updatedAt = LocalDateTime.now();
    }

    // 문제를 게시한다. 모집 중(OPEN) 상태로 바꾸고 게시 시각을 기록한다.
    public void publish() {
        this.status = ProblemStatus.OPEN;
        this.publishedAt = LocalDateTime.now();
    }

    // 임시 저장 문제를 삭제한다. 행은 지우지 않고 취소(CANCELED) 상태로 바꾼다. 비어 있는 값은 그대로 둔다.
    public void cancel() {
        this.status = ProblemStatus.CANCELED;
        this.updatedAt = LocalDateTime.now();
    }

    // 모집 중(OPEN)인 문제를 마감(CLOSED)으로 바꾼다.
    public void close() {
        if (this.status == ProblemStatus.OPEN) {
            this.status = ProblemStatus.CLOSED;
        }
    }

    /**
     * 관리자가 문제를 숨긴다.
     */
    public void hide() {
        this.status = ProblemStatus.HIDDEN;
    }

    /**
     * 숨김을 해제한다. 마감 시각이 지났으면 마감, 아니면 모집 중으로 돌린다.
     *
     * @param now 현재 시각
     */
    public void unhide(LocalDateTime now) {
        boolean expired = this.deadlineAt != null && !this.deadlineAt.isAfter(now);
        this.status = expired ? ProblemStatus.CLOSED : ProblemStatus.OPEN;
    }
}
