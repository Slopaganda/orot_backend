package com.slop.orot.domain.answerreview.entity;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.submission.entity.Submission;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * [MATCH-003] 기업이 통과 풀이의 참여자에게 한 연락처 요청. 기업과 풀이마다 한 행만 둔다.
 * 이메일은 요청 시점 값을 저장해 두고, 참여자가 나중에 동의를 철회하거나 이메일을 바꿔도 되돌리지 않는다.
 * */
@Entity
@Table(name = "tbl_contact_request",
        uniqueConstraints = @UniqueConstraint(columnNames = {"company_id", "submission_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContactRequest {

    // 거절된 뒤 다시 요청할 수 있을 때까지 기다리는 기간
    public static final Duration RETRY_AFTER = Duration.ofDays(7);
    // 처음 요청과 재요청 한 번
    public static final short MAX_REQUESTS = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long contactRequestId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false)
    private Submission submission;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ContactRequestStatus status;

    @Column(length = 100)
    private String providedEmail;

    @Column(nullable = false)
    private short requestCount;

    @Column(nullable = false, updatable = false)
    private LocalDateTime requestedAt;

    @Column(nullable = false)
    private LocalDateTime lastRequestedAt;

    // 동의를 확인한 결과로 만든다. 제공할 이메일이 있으면 PROVIDED, 없으면 DENIED
    @Builder
    private ContactRequest(Company company, Submission submission, String providedEmail, LocalDateTime now) {
        this.company = company;
        this.submission = submission;
        this.status = statusOf(providedEmail);
        this.providedEmail = providedEmail;
        this.requestCount = 1;
        this.requestedAt = now;
        this.lastRequestedAt = now;
    }

    /**
     * 다시 요청할 수 있는 시각. 거절된 첫 요청일 때만 마지막 요청 7일 뒤이고, 그 밖에는 null이다.
     * 응답의 canRequestAgainAt과 재요청 가능 판단이 같은 값을 쓴다.
     *
     * @return 다시 요청할 수 있는 시각, 다시 요청할 수 없으면 null
     * */
    public LocalDateTime canRequestAgainAt() {
        if (status != ContactRequestStatus.DENIED || requestCount >= MAX_REQUESTS) {
            return null;
        }
        return lastRequestedAt.plus(RETRY_AFTER);
    }

    /**
     * @param now 기준 시각
     * @return 거절된 첫 요청이고 기다리는 기간이 지났으면 true
     * */
    public boolean canRequestAgain(LocalDateTime now) {
        LocalDateTime at = canRequestAgainAt();
        return at != null && !now.isBefore(at);
    }

    /**
     * @return 더 요청해도 결과가 바뀌지 않으면 true (이미 받았거나, 재요청까지 거절됨)
     * */
    public boolean isFinished() {
        return status == ContactRequestStatus.PROVIDED || requestCount >= MAX_REQUESTS;
    }

    /**
     * 재요청. 동의 여부를 다시 확인한 결과로 갱신한다.
     *
     * @param providedEmail 동의했으면 지금의 이메일, 아니면 null
     * @param now           요청 시각
     * */
    public void requestAgain(String providedEmail, LocalDateTime now) {
        if (!canRequestAgain(now)) {
            throw new IllegalStateException("다시 요청할 수 없는 연락처 요청입니다.");
        }
        this.status = statusOf(providedEmail);
        this.providedEmail = providedEmail;
        this.requestCount++;
        this.lastRequestedAt = now;
    }

    private static ContactRequestStatus statusOf(String providedEmail) {
        return providedEmail == null ? ContactRequestStatus.DENIED : ContactRequestStatus.PROVIDED;
    }
}
