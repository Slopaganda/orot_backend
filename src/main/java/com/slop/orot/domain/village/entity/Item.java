package com.slop.orot.domain.village.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tbl_item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long itemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ItemTab tab;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @Column(nullable = false, length = 200)
    private String description;

    // 살 때 쓰는 포인트
    @Column(nullable = false)
    private int price;

    // 화면이 그릴 3D 모델 이름. 화면의 모델 파일 이름과 같다
    @Column(nullable = false, unique = true, length = 50)
    private String modelName;

    @Builder
    private Item(ItemTab tab, String name, String description, int price, String modelName) {
        this.tab = tab;
        this.name = name;
        this.description = description;
        this.price = price;
        this.modelName = modelName;
    }
}
