package com.slop.orot.domain.village.entity;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_village")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Village {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long villageId;

    // 회원마다 마을 하나
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    // 지금까지 받은 포인트의 합. 써도 줄지 않는다
    @Column(nullable = false)
    private int totalPoint;

    // 아직 쓰지 않은 포인트
    @Column(nullable = false)
    private int balance;

    // 구매하거나 배치를 저장할 때마다 1씩 커진다
    @Column(nullable = false)
    private int version;

    @Column(nullable = false, updatable = false, insertable = false)
    private LocalDateTime createdAt;

    @Builder
    private Village(User user) {
        this.user = user;
    }

    // 포인트를 받는다. 마을 모습은 그대로라 버전을 올리지 않는다
    public void earn(int point) {
        this.totalPoint += point;
        this.balance += point;
    }

    // 아이템 값을 낸다. 포인트가 충분한지는 호출하는 쪽에서 먼저 확인한다
    public void pay(int price) {
        this.balance -= price;
    }

    // 마을 모습이 바뀌었음을 표시한다
    public void increaseVersion() {
        this.version++;
    }
}
