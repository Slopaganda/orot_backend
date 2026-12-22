package com.slop.orot.domain.village.repository;

import com.slop.orot.domain.village.entity.Village;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface VillageRepository extends JpaRepository<Village, Long> {

    // 마을 행을 잠그고 읽는다. 같은 마을의 구매, 배치 저장, 포인트 지급이 줄을 서서 하나씩 처리된다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Village v where v.user.userId = :userId")
    Optional<Village> findByUserIdForUpdate(@Param("userId") Long userId);

    // 빈 마을을 만든다. 동시에 두 번 요청돼도 오류 없이 한 번만 만들어진다.
    @Modifying
    @Query(value = """
            insert into tbl_village (user_id)
            values (:userId)
            on conflict (user_id) do nothing
            """, nativeQuery = true)
    void addIfAbsent(@Param("userId") Long userId);

    // 마을을 잠그고 읽는다. 아직 없으면 빈 마을을 만들어 읽는다.
    default Village getOrCreateForUpdate(Long userId) {
        return findByUserIdForUpdate(userId).orElseGet(() -> {
            addIfAbsent(userId);
            return findByUserIdForUpdate(userId).orElseThrow();
        });
    }
}
