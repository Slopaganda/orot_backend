package com.slop.orot.domain.user.repository;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByNickname(String nickname);

    Optional<User> findByMember_MemberId(Long memberId);

    Optional<User> findByNickname(String nickname);

    // [SUB-001, 005] 참여하기에서 사용자 행을 잠근다. 같은 사용자의 참여 요청이 줄을 서서, 뒤 요청이 앞 요청의 결과를 보고 검사한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.member.memberId = :memberId")
    Optional<User> findByMemberIdForUpdate(@Param("memberId") Long memberId);
}
