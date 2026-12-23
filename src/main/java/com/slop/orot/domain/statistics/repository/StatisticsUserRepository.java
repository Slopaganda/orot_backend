package com.slop.orot.domain.statistics.repository;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StatisticsUserRepository extends Repository<User, Long> {

    // 역량 행이 아직 없는 사용자도 잠근다. 같은 사용자의 통계 갱신은 한 번에 하나만 진행한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.userId = :userId")
    Optional<User> findByIdForUpdate(@Param("userId") Long userId);
}
