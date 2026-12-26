package com.slop.orot.domain.village.repository;

import com.slop.orot.domain.village.entity.Item;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ItemRepository extends JpaRepository<Item, Long> {

    // 상점의 아이템을 모두 조회한다. 탭 안에서 싼 것부터 보이게 가격순으로 읽고, 가격이 같으면 ID 순으로 읽는다.
    List<Item> findAllByOrderByPriceAscItemIdAsc();
}
