package com.slop.orot.domain.notification.repository;

import com.slop.orot.domain.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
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

    // 다른 사람의 알림은 조회되지 않는다.
    Optional<Notification> findByNotificationIdAndUserUserId(Long notificationId, Long userId);
}
