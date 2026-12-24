package com.slop.orot.domain.member.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

// [AUTH-008] 회원에 연결된 소셜 계정. 한 회원이 서비스마다 하나씩 연결할 수 있다
@Entity
@Table(name = "tbl_social_account", uniqueConstraints = {
        @UniqueConstraint(name = "uq_social_account_provider_user", columnNames = {"provider", "provider_user_id"}),
        @UniqueConstraint(name = "uq_social_account_member_provider", columnNames = {"member_id", "provider"})
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SocialAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long socialAccountId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SocialProvider provider;

    // 소셜 서비스가 준 고유 회원 ID. 이메일은 바뀔 수 있어 쓰지 않는다
    @Column(nullable = false)
    private String providerUserId;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    private SocialAccount(Member member, SocialProvider provider, String providerUserId) {
        this.member = member;
        this.provider = provider;
        this.providerUserId = providerUserId;
    }
}
