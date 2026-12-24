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

    Optional<Village> findByUser_UserId(Long userId);

    // 구경할 마을을 무작위로 하나 고른다. 지금 보는 마을(current)은 다른 곳이 없을 때만 고른다.
    @Query(value = """
            select v.*
            from tbl_village v
            join tbl_user u on u.user_id = v.user_id
            join tbl_member m on m.member_id = u.member_id
            where v.user_id <> :userId
              and v.is_private = false
              and m.status = 'ACTIVE'
              and exists (
                  select 1
                  from tbl_village_item vi
                  where vi.village_id = v.village_id
                    and vi.x is not null
              )
            order by (u.nickname = :current), random()
            limit 1
            """, nativeQuery = true)
    Optional<Village> findRandomToVisit(@Param("userId") Long userId, @Param("current") String current);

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
