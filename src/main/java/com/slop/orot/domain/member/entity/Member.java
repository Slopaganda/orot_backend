package com.slop.orot.domain.member.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_member")
@EntityListeners(AuditingEntityListener.class)
@DynamicUpdate
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long memberId;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    // BCrypt 해시. 소셜로만 가입한 회원은 비밀번호가 없어 null이다
    @Column(length = 100)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberStatus status;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public void suspend() {
        this.status = MemberStatus.SUSPENDED;
    }

    public void activate() {
        this.status = MemberStatus.ACTIVE;
    }

    @Builder
    private Member(String email, String password, Role role) {
        this.email = email;
        this.password = password;
        this.role = role;
        this.status = MemberStatus.ACTIVE;
    }

    public boolean hasPassword() {
        return password != null;
    }

    // 기업 정보처럼 회원 테이블 밖의 값을 저장해도 마지막 저장 시각이 남도록 수정 시각을 갱신한다.
    public void touchUpdatedAt() {
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 비밀번호를 바꾼다. 해시는 호출하는 쪽(MemberService)이 만들어서 넘긴다.
     *
     * @param encodedPassword BCrypt로 해시한 새 비밀번호
     */
    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    /**
     * 회원 탈퇴 처리. 계정 상태를 INACTIVE로 바꾼다.
     * 풀이와 평가 기록은 지우지 않고 그대로 남긴다.
     */
    public void withdraw() {
        this.status = MemberStatus.INACTIVE;
    }
}
