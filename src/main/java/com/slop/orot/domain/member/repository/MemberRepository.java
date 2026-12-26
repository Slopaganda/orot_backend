package com.slop.orot.domain.member.repository;

import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByEmail(String email);

    Optional<Member> findByEmail(String email);

    /**
     * 대소문자를 구분하지 않고 이메일로 회원을 찾는다. 여러 명이면 글자가 똑같은 회원, 먼저 가입한 회원 순으로 고른다.
     *
     * @param email 찾을 이메일
     * @return 회원, 없으면 빈 Optional
     */
    @Query("""
            select m from Member m
            where lower(m.email) = lower(:email)
            order by case when m.email = :email then 0 else 1 end, m.memberId
            limit 1
            """)
    Optional<Member> findByEmailIgnoringCase(@Param("email") String email);

    /**
     * 회원 행을 잠그고 조회한다. 같은 회원을 동시에 처리해도 한 번만 반영된다.
     *
     * @param memberId 회원 ID
     * @return 회원, 없으면 빈 Optional
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.memberId = :memberId")
    Optional<Member> findByIdForUpdate(@Param("memberId") Long memberId);

    /**
     * 유형, 상태, 이메일, 회원 ID 검색어로 거른 회원을 조회한다.
     *
     * @param roles    포함할 회원 유형
     * @param statuses 포함할 계정 상태
     * @param pattern  이메일 또는 회원 ID에 적용할 LIKE 패턴
     * @param pageable 페이지와 정렬
     * @return 조건에 맞는 회원
     */
    @Query("""
            select m from Member m
            where m.role in :roles
              and m.status in :statuses
              and (cast(m.memberId as string) like :pattern escape '!'
                or lower(m.email) like :pattern escape '!')
            """)
    Page<Member> search(@Param("roles") Collection<Role> roles,
                        @Param("statuses") Collection<MemberStatus> statuses,
                        @Param("pattern") String pattern,
                        Pageable pageable);
}
