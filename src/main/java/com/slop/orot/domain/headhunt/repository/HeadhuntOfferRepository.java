package com.slop.orot.domain.headhunt.repository;

import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.entity.OfferStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HeadhuntOfferRepository extends JpaRepository<HeadhuntOffer, Long> {

    // 만료 처리는 1분마다 돌아서, 상태로 거를 때는 기한이 지난 PENDING을 EXPIRED로 본다. (HeadhuntOffer.statusAt과 같은 기준)
    String STATUS_CONDITION = """
             and (:status is null
                  or (o.status = :status
                      and not (o.status = com.slop.orot.domain.headhunt.entity.OfferStatus.PENDING
                               and o.createdAt <= :expireBefore))
                  or (:status = com.slop.orot.domain.headhunt.entity.OfferStatus.EXPIRED
                      and o.status = com.slop.orot.domain.headhunt.entity.OfferStatus.PENDING
                      and o.createdAt <= :expireBefore))
            """;

    // [HEAD-005] 구직자가 받은 제안을 최신순으로 한 페이지 읽는다. 상태가 null이면 전체.
    @Query(value = """
            select o from HeadhuntOffer o
            join fetch o.company
            join fetch o.field
            where o.user.userId = :userId
            """ + STATUS_CONDITION + " order by o.createdAt desc, o.offerId desc",
            countQuery = "select count(o) from HeadhuntOffer o where o.user.userId = :userId" + STATUS_CONDITION)
    Page<HeadhuntOffer> findReceived(@Param("userId") Long userId,
                                     @Param("status") OfferStatus status,
                                     @Param("expireBefore") LocalDateTime expireBefore,
                                     Pageable pageable);

    // [HEAD-005] 기업이 보낸 제안을 최신순으로 한 페이지 읽는다. 상태가 null이면 전체.
    @Query(value = """
            select o from HeadhuntOffer o
            join fetch o.user u
            join fetch u.member
            join fetch o.field
            where o.company.companyId = :companyId
            """ + STATUS_CONDITION + " order by o.createdAt desc, o.offerId desc",
            countQuery = "select count(o) from HeadhuntOffer o where o.company.companyId = :companyId" + STATUS_CONDITION)
    Page<HeadhuntOffer> findSent(@Param("companyId") Long companyId,
                                 @Param("status") OfferStatus status,
                                 @Param("expireBefore") LocalDateTime expireBefore,
                                 Pageable pageable);

    // [HEAD-003] 이 기업이 한 구직자에게 보낸 제안을 최신순으로 모두 읽는다.
    @Query("""
            select o from HeadhuntOffer o
            where o.company.companyId = :companyId and o.user.userId = :userId
            order by o.createdAt desc, o.offerId desc
            """)
    List<HeadhuntOffer> findAllSentTo(@Param("companyId") Long companyId, @Param("userId") Long userId);

    // [HEAD-009, HEAD-010] 제안 행만 잠그고 읽는다. 수락, 거절, 취소가 겹치면 먼저 온 하나만 처리된다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from HeadhuntOffer o where o.offerId = :offerId")
    Optional<HeadhuntOffer> findByIdForUpdate(@Param("offerId") Long offerId);

    // [HEAD-005] 구직자가 받은 제안을 상태별로 센다. 하나도 없는 상태는 결과에 없다.
    @Query(nativeQuery = true, value = """
            select o.status as status, count(*) as count
            from (select case when status = 'PENDING' and created_at <= :expireBefore then 'EXPIRED'
                              else status end as status
                  from tbl_headhunt_offer
                  where user_id = :userId) o
            group by o.status
            """)
    List<OfferStatusCount> countByStatus(@Param("userId") Long userId,
                                         @Param("expireBefore") LocalDateTime expireBefore);

    // [HEAD-005] 기업이 보낸 제안을 상태별로 센다. 하나도 없는 상태는 결과에 없다.
    @Query(nativeQuery = true, value = """
            select o.status as status, count(*) as count
            from (select case when status = 'PENDING' and created_at < :expireBefore then 'EXPIRED'
                              else status end as status
                  from tbl_headhunt_offer
                  where company_id = :companyId) o
            group by o.status
            """)
    List<OfferStatusCount> countSentByStatus(@Param("companyId") Long companyId,
                                             @Param("expireBefore") LocalDateTime expireBefore);

    // [HEAD-010] 답변 기한이 지난 제안을 한 번에 만료로 바꾼다.
    // 수락이나 취소로 잠긴 제안은 기다리지 않고 건너뛴다(SKIP LOCKED). 건너뛴 제안은 다음 실행(1분 뒤)에 만료된다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(nativeQuery = true, value = """
            update tbl_headhunt_offer
            set status = 'EXPIRED'
            where status = 'PENDING'
              and offer_id in (
                    select offer_id from tbl_headhunt_offer
                    where status = 'PENDING' and created_at <= :expireBefore
                    for update skip locked)
            """)
    int expirePending(@Param("expireBefore") LocalDateTime expireBefore);

    interface OfferStatusCount {
        OfferStatus getStatus();

        long getCount();
    }
}
