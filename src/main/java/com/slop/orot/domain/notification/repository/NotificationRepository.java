package com.slop.orot.domain.notification.repository;

import com.slop.orot.domain.notification.entity.Notification;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // 내 알림을 최신순으로 조회한다. 문제 제목을 읽을 때 N+1이 나지 않게 풀이와 문제를 함께 가져온다.
    @Query(value = """
            select n from Notification n
            join fetch n.submission s
            join fetch s.problem
            where n.user.userId = :userId
            order by n.notificationId desc
            """,
            countQuery = "select count(n) from Notification n where n.user.userId = :userId")
    Page<Notification> findMine(@Param("userId") Long userId, Pageable pageable);

    long countByUserUserIdAndReadAtIsNull(Long userId);

    // 본인 알림만 쓰기 잠금을 걸고 읽는다. 읽음 요청이 겹쳐도 처음 읽은 시각이 덮어써지지 않는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notification n where n.notificationId = :notificationId and n.user.userId = :userId")
    Optional<Notification> findByIdAndUserIdForUpdate(@Param("notificationId") Long notificationId,
                                                      @Param("userId") Long userId);
}
