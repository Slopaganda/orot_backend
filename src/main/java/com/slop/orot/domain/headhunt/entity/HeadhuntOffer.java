package com.slop.orot.domain.headhunt.entity;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_headhunt_offer")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HeadhuntOffer {

    // 제안에 답할 수 있는 날 수. 마지막 날은 보낸 시각과 관계없이 밤 12시까지 답할 수 있다
    public static final int ANSWER_DAYS = 7;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long offerId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    // 제안을 받은 구직자
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "field_id", nullable = false)
    private Field field;

    @Column(nullable = false, length = 50)
    private String positionName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EmploymentType employmentType;

    @Column(nullable = false, length = 50)
    private String location;

    @Column(nullable = false, length = 500)
    private String message;

    // 수락할 때의 이메일. 수락하지 않았으면 null
    private String providedEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OfferStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 수락하거나 거절한 시각. 취소와 만료는 null
    private LocalDateTime respondedAt;

    @Builder
    private HeadhuntOffer(Company company, User user, Field field, String positionName,
                          EmploymentType employmentType, String location, String message, LocalDateTime now) {
        this.company = company;
        this.user = user;
        this.field = field;
        this.positionName = positionName;
        this.employmentType = employmentType;
        this.location = location;
        this.message = message;
        this.status = OfferStatus.PENDING;
        this.createdAt = now;
    }

    // 이 시각보다 먼저 보낸 답변 대기 제안은 기한이 지났다. SQL로 만료를 가릴 때도 쓴다
    public static LocalDateTime expireBefore(LocalDateTime now) {
        return now.toLocalDate().minusDays(ANSWER_DAYS).atStartOfDay();
    }

    // 답변 기한. 화면에 날짜만 보이므로("12.24까지") 다음 날 0시가 아니라 그날의 마지막 1초로 둔다
    public LocalDateTime getExpiresAt() {
        return createdAt.toLocalDate().plusDays(ANSWER_DAYS).atTime(23, 59, 59);
    }

    // 만료 처리는 1분마다 돌기 때문에, 아직 PENDING이어도 기한이 지났으면 만료로 본다.
    public OfferStatus statusAt(LocalDateTime now) {
        if (status == OfferStatus.PENDING && createdAt.isBefore(expireBefore(now))) {
            return OfferStatus.EXPIRED;
        }
        return status;
    }

    // 수락한다. 제안한 기업에 보여 줄 이메일을 이때의 값으로 저장한다.
    public void accept(String email, LocalDateTime now) {
        validatePending(now);
        this.status = OfferStatus.ACCEPTED;
        this.providedEmail = email;
        this.respondedAt = now;
    }

    public void reject(LocalDateTime now) {
        validatePending(now);
        this.status = OfferStatus.REJECTED;
        this.respondedAt = now;
    }

    // 기업이 취소한다. 구직자가 답한 것이 아니라서 답한 시각은 남기지 않는다.
    public void cancel(LocalDateTime now) {
        validatePending(now);
        this.status = OfferStatus.CANCELED;
    }

    private void validatePending(LocalDateTime now) {
        if (statusAt(now) != OfferStatus.PENDING) {
            throw new IllegalStateException("답변 대기 중인 제안만 바꿀 수 있습니다.");
        }
    }
}
