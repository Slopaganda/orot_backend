package com.slop.orot.domain.village.repository;

import com.slop.orot.domain.village.entity.Village;
import com.slop.orot.domain.village.entity.VillageItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VillageItemRepository extends JpaRepository<VillageItem, Long> {

    // 마을의 아이템을 보관함에 있는 것까지 산 순서대로 읽는다. 이름과 모델도 필요해 상점 아이템을 함께 읽는다.
    @Query("""
            select vi
            from VillageItem vi
            join fetch vi.item
            where vi.village = :village
            order by vi.villageItemId asc
            """)
    List<VillageItem> findAllWithItem(@Param("village") Village village);
}
