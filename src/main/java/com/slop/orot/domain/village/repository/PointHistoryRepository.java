package com.slop.orot.domain.village.repository;

import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.village.dto.FieldPoint;
import com.slop.orot.domain.village.entity.PointHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PointHistoryRepository extends JpaRepository<PointHistory, Long> {

    // 이 문제로 이미 포인트를 받았는지
    boolean existsByUserAndPracticeProblem(User user, PracticeProblem practiceProblem);

    Optional<PointHistory> findByUserAndPracticeProblem(User user, PracticeProblem practiceProblem);

    /**
     * 분야별로 받은 포인트의 합을 많은 순서로 조회
     * 합이 같으면 그 합에 먼저 도달한 분야가 앞에 온다. 첫 번째 분야가 칭호에 쓰인다.
     *
     * @param userId 참여자 ID
     * @param untilId 이 내역까지만 더한다, null이면 전체
     * @return 포인트를 받은 적이 있는 분야와 합, 없으면 빈 목록
     * */
    @Query("""
            select new com.slop.orot.domain.village.dto.FieldPoint(f.fieldId, f.fieldName, sum(h.point))
            from PointHistory h
            join h.practiceProblem p
            join p.field f
            where h.user.userId = :userId
              and (:untilId is null or h.pointHistoryId <= :untilId)
            group by f.fieldId, f.fieldName
            order by sum(h.point) desc, max(h.pointHistoryId) asc
            """)
    List<FieldPoint> sumByField(@Param("userId") Long userId, @Param("untilId") Long untilId);

    /**
     * 통과했지만 아직 포인트를 받지 못한 풀이의 ID를 채점이 끝난 순서대로 조회
     * 마을이 생기기 전에 통과한 풀이와, 채점 뒤 지급에 실패한 풀이가 여기에 나온다.
     *
     * @return 풀이 ID 목록, 없으면 빈 목록
     * */
    @Query("""
            select s.practiceSubmissionId
            from PracticeSubmission s
            where s.passed = true
              and not exists (
                  select 1
                  from PointHistory h
                  where h.user = s.user
                    and h.practiceProblem = s.practiceProblem
              )
            order by s.evaluatedAt asc, s.practiceSubmissionId asc
            """)
    List<Long> findUnrewardedSubmissionIds();

    /**
     * 이 문제를 처음 통과한 풀이의 ID를 조회
     * 포인트는 처음 통과한 풀이로 받으므로, 평가 결과에 받은 포인트를 보여 줄지 정할 때 쓴다.
     *
     * @param user 참여자
     * @param practiceProblem 연습 문제
     * @param pageable 첫 건만 읽도록 크기를 1로 준다
     * @return 처음 통과한 풀이 ID, 통과한 적이 없으면 빈 목록
     * */
    @Query("""
            select s.practiceSubmissionId
            from PracticeSubmission s
            where s.user = :user
              and s.practiceProblem = :practiceProblem
              and s.passed = true
            order by s.evaluatedAt asc, s.practiceSubmissionId asc
            """)
    List<Long> findPassedSubmissionIds(@Param("user") User user,
                                       @Param("practiceProblem") PracticeProblem practiceProblem,
                                       Pageable pageable);

    /**
     * 받은 포인트와 쓴 포인트를 합쳐 최신순으로 한 페이지 조회
     * 받은 기록은 tbl_point_history에, 쓴 기록은 아이템을 산 tbl_village_item에 있다.
     *
     * @param userId 참여자 ID
     * @param pageable 페이지 번호와 크기
     * @return 받은 기록과 쓴 기록 한 페이지
     * */
    @Query(value = """
            select 'EARN' as type, h.point as point, h.created_at as occurred_at,
                   p.practice_problem_id as practice_problem_id, p.title as problem_title, f.field_name as field_name,
                   cast(null as bigint) as village_item_id, cast(null as varchar) as item_name,
                   h.point_history_id as record_id
            from tbl_point_history h
            join tbl_practice_problem p on p.practice_problem_id = h.practice_problem_id
            join tbl_field f on f.field_id = p.field_id
            where h.user_id = :userId
            union all
            select 'SPEND', vi.price_paid, vi.purchased_at,
                   null, null, null,
                   vi.village_item_id, i.name,
                   vi.village_item_id
            from tbl_village_item vi
            join tbl_village v on v.village_id = vi.village_id
            join tbl_item i on i.item_id = vi.item_id
            where v.user_id = :userId
            order by occurred_at desc, type desc, record_id desc
            """,
            countQuery = """
            select (select count(*) from tbl_point_history h where h.user_id = :userId)
                 + (select count(*)
                    from tbl_village_item vi
                    join tbl_village v on v.village_id = vi.village_id
                    where v.user_id = :userId)
            """,
            nativeQuery = true)
    Page<PointRecord> findRecords(@Param("userId") Long userId, Pageable pageable);
}
