package com.slop.orot.domain.user.entity;

import com.slop.orot.domain.member.entity.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private Member member;

    @Column(nullable = false, unique = true, length = 20)
    private String nickname;

    @Column(name = "is_agreed")
    private boolean isAgreed;

    private LocalDateTime agreedAt;

    // [HEAD-001] 기업에게 포지션 제안 받기 설정. 켜야만 기업에 닉네임과 통과한 풀이가 보인다
    @Column(name = "is_headhunt_open", nullable = false)
    private boolean isHeadhuntOpen;

    @Builder
    private User(Member member, String nickname) {
        this.member = member;
        this.nickname = nickname;
        this.isAgreed = true;
        this.agreedAt = LocalDateTime.now();
    }

    /**
     * 닉네임을 바꾼다. 중복 검사는 호출하는 쪽(UserService)에서 먼저 한다.
     * 닉네임은 회원 테이블 밖의 값이라, 마지막 수정 시각이 남도록 회원의 수정 시각을 함께 갱신한다.
     *
     * @param nickname 새 닉네임
     * */
    public void changeNickname(String nickname) {
        this.nickname = nickname;
        this.member.touchUpdatedAt();
    }

    /**
     * [USER-004] 기업에 이메일을 제공하는 데 다시 동의한다. 동의 시각을 지금으로 새로 적는다.
     * 이미 동의한 상태면 처음 동의한 시각을 지키려고 아무것도 바꾸지 않는다.
     *
     * @param now 동의 시각
     * */
    public void agreeEmailProvision(LocalDateTime now) {
        if (this.isAgreed) {
            return;
        }
        this.isAgreed = true;
        this.agreedAt = now;
    }

    /**
     * [USER-004] 이메일 제공 동의를 철회한다. 동의하지 않은 상태이므로 동의 시각도 비운다.
     * 이미 기업에 제공된 이메일은 되돌리지 않는다(이후 요청만 막힌다).
     * */
    public void revokeEmailProvision() {
        this.isAgreed = false;
        this.agreedAt = null;
    }

    // [HEAD-001] 포지션 제안 받기를 켜거나 끈다.
    public void changeHeadhuntOpen(boolean isOpen) {
        this.isHeadhuntOpen = isOpen;
    }
}
