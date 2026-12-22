package com.slop.orot.domain.village.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_village_item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VillageItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long villageItemId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "village_id", nullable = false)
    private Village village;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    // 칸 위치. 보관함에 있으면 x, y 모두 null
    private Integer x;

    private Integer y;

    // 바라보는 방향, 0~3
    @Column(nullable = false)
    private int direction;

    // 살 때 낸 포인트. 나중에 가격이 바뀌어도 그대로 둔다
    @Column(nullable = false, updatable = false)
    private int pricePaid;

    @Column(nullable = false, updatable = false, insertable = false)
    private LocalDateTime purchasedAt;

    @Builder
    private VillageItem(Village village, Item item, Integer x, Integer y) {
        this.village = village;
        this.item = item;
        this.x = x;
        this.y = y;
        this.pricePaid = item.getPrice();
    }

    // 자리와 방향을 바꾼다. x, y가 null이면 보관함에 넣는다
    public void place(Integer x, Integer y, int direction) {
        this.x = x;
        this.y = y;
        this.direction = direction;
    }

    public boolean isPlaced() {
        return x != null;
    }
}
