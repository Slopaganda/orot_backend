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

    @Builder
    private User(Member member, String nickname) {
        this.member = member;
        this.nickname = nickname;
        this.isAgreed = true;
        this.agreedAt = LocalDateTime.now();
    }

    /**
     * 닉네임을 바꾼다. 중복 검사는 호출하는 쪽(UserService)에서 먼저 한다.
     *
     * @param nickname 새 닉네임
     * */
    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }
}
