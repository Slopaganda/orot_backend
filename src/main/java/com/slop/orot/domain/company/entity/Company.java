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

    @Builder
    private Company(Member member, String companyName, String businessNumber, String industry, String introduction) {
        this.member = member;
        this.companyName = companyName;
        this.businessNumber = businessNumber;
        this.processStatus = CompanyStatus.PENDING;
        this.introduction = introduction;
        this.industry = industry;
    }
}
