package com.slop.orot.domain.user.repository;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    // 내 이메일 전달 내역. 두 테이블의 기록을 합쳐 읽는다. type이 빈 문자열이면 두 종류를 모두 읽는다
    String EMAIL_TRANSFERS = """
            SELECT 'OFFER' AS type, c.company_name AS company_name, o.position_name AS title,
                   o.responded_at AS sent_at, o.offer_id AS offer_id, CAST(NULL AS BIGINT) AS submission_id
              FROM tbl_headhunt_offer o
              JOIN tbl_company c ON c.company_id = o.company_id
             WHERE o.user_id = :userId AND o.status = 'ACCEPTED' AND :type IN ('', 'OFFER')
             UNION ALL
            SELECT 'PROBLEM', c.company_name, p.title,
                   r.last_requested_at, CAST(NULL AS BIGINT), s.submission_id
              FROM tbl_contact_request r
              JOIN tbl_submission s ON s.submission_id = r.submission_id
              JOIN tbl_problem p ON p.problem_id = s.problem_id
              JOIN tbl_company c ON c.company_id = r.company_id
             WHERE s.user_id = :userId AND r.status = 'PROVIDED' AND :type IN ('', 'PROBLEM')
            """;

    // 최신순. 같은 시각이어도 페이지마다 순서가 흔들리지 않게 종류와 ID를 덧붙인다
    @Query(value = "SELECT t.type AS \"type\", t.company_name AS \"companyName\", t.title AS \"title\", "
            + "t.sent_at AS \"sentAt\", t.offer_id AS \"offerId\", t.submission_id AS \"submissionId\" "
            + "FROM (" + EMAIL_TRANSFERS + ") t "
            + "ORDER BY t.sent_at DESC, t.type, t.offer_id DESC, t.submission_id DESC",
            countQuery = "SELECT COUNT(*) FROM (" + EMAIL_TRANSFERS + ") t",
            nativeQuery = true)
    Page<EmailTransferRow> findEmailTransfers(@Param("userId") Long userId, @Param("type") String type, Pageable pageable);
}
