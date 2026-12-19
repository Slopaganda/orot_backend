package com.slop.orot.domain.company.entity;

import com.slop.orot.domain.member.entity.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_company")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long companyId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_Id", nullable = false, unique = true)
    private Member member;

    @Column(nullable = false, length = 50)
    private String companyName;

    @Column(columnDefinition = "TEXT")
    private String introduction;

    @Column(length = 30)
    private String industry;

    @Column(length = 500)
    private String imageUrl;

    @Column(nullable = false, unique = true, length = 10)
    private String businessNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CompanyStatus processStatus;

    private LocalDateTime processedAt;

    // 승인 또는 반려 사유를 500자 이내로 받음
    @Column(columnDefinition = "TEXT")
    private String processedReason;

    @Builder
    private Company(Member member, String companyName, String businessNumber, String industry, String introduction) {
        this.member = member;
        this.companyName = companyName;
        this.businessNumber = businessNumber;
        this.processStatus = CompanyStatus.PENDING;
        this.introduction = introduction;
        this.industry = industry;
    }

    // 산업 분야와 기업 소개를 저장한다. 반려된 기업은 저장하면 다시 심사 대상이 되고, 그 밖의 상태는 그대로다.
    public void updateProfile(String industry, String introduction) {
        this.industry = industry;
        this.introduction = introduction;
        if (this.processStatus == CompanyStatus.REJECTED) {
            this.processStatus = CompanyStatus.PENDING;
            this.processedAt = null;
            this.processedReason = null;
        }
        // 관리자 목록에서 최신순으로 다시 올라오도록 회원의 수정 시각도 갱신한다
        this.member.touchUpdatedAt();
    }

    // 대표 이미지 주소를 바꾼다. null이면 기본 이미지로 돌아간다. 수정 시각도 갱신한다
    public void changeImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
        this.member.touchUpdatedAt();
    }

    // 관리자 승인(사유선택)
    public void approve(String reason) {
        this.processStatus = CompanyStatus.APPROVED;
        this.processedAt = LocalDateTime.now();
        this.processedReason = reason;
    }

    // 관리자 반려. 정보를 고쳐 저장하면 updateProfile()이 다시 심사 대상으로 되돌림
    public void reject(String reason) {
        this.processStatus = CompanyStatus.REJECTED;
        this.processedAt = LocalDateTime.now();
        this.processedReason = reason;
    }
}
