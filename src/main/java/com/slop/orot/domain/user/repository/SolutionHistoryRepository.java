package com.slop.orot.domain.user.repository;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.user.dto.SolutionHistoryItemResponse;
import com.slop.orot.domain.user.dto.SolutionType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * [USER-003] 실무 풀이(tbl_submission)와 연습 풀이(tbl_practice_submission)를 한 목록으로 읽는다.
 *
 * 두 테이블을 합친 뒤에 정렬하고 잘라야 페이지가 맞기 때문에 UNION ALL을 쓰는 SQL로 직접 조회한다.
 * JPQL로는 서로 다른 두 엔티티를 합쳐서 한 번에 페이지로 자르기 어렵다.
 * 취소한 실무 풀이(CANCELED)는 푼 문제가 아니므로 뺀다.
 * */
@Repository
@RequiredArgsConstructor
public class SolutionHistoryRepository {

    // 두 풀이를 같은 칸으로 맞춰 합친다. 한쪽에만 있는 칸은 다른 쪽에서 null(expired는 false)로 채운다.
    // :includeCompany, :includePractice가 false인 쪽은 행이 나오지 않는다.
    // 정렬 시각이 같으면 종류, 풀이 ID 순으로 한 번 더 정렬해 페이지를 넘겨도 순서가 흔들리지 않게 한다.
    // 실무 풀이의 정렬 시각은 제출했으면 제출 시각, 아직 제출 전이면 마지막으로 저장한 시각(updated_at)이다.
    // created_at을 쓰면, 취소한 공개 문제에 다시 참여했을 때(restart는 같은 행을 다시 쓴다) 처음 참여한 옛 시각으로 밀려난다.
    // updated_at은 다시 참여할 때와 임시 저장할 때마다 바뀌므로, 작성 중인 풀이는 마지막으로 손댄 순서로 올라온다.
    private static final String PAGE_SQL = """
            select h.*
            from (
                select 'COMPANY'                              as type,
                       s.submission_id                        as submission_id,
                       p.problem_id                           as problem_id,
                       p.title                                as title,
                       s.status                               as status,
                       coalesce(s.submitted_at, s.updated_at) as activity_at,
                       c.company_name                         as company_name,
                       (s.status = 'DRAFT' and s.deadline_at <= :now) as expired,
                       cast(null as varchar)                  as field_name,
                       cast(null as varchar)                  as difficulty,
                       cast(null as integer)                  as total_score,
                       cast(null as boolean)                  as passed
                from tbl_submission s
                join tbl_problem p on p.problem_id = s.problem_id
                join tbl_company c on c.company_id = p.company_id
                where :includeCompany
                  and s.user_id = :userId
                  and s.status <> 'CANCELED'

                union all

                select 'PRACTICE',
                       ps.practice_submission_id,
                       pp.practice_problem_id,
                       pp.title,
                       ps.status,
                       ps.created_at,
                       cast(null as varchar),
                       false,
                       f.field_name,
                       pp.difficulty,
                       ps.total_score,
                       ps.passed
                from tbl_practice_submission ps
                join tbl_practice_problem pp on pp.practice_problem_id = ps.practice_problem_id
                join tbl_field f on f.field_id = pp.field_id
                where :includePractice
                  and ps.user_id = :userId
            ) h
            order by h.activity_at desc, h.type asc, h.submission_id desc
            limit :limit offset :offset
            """;

    // 위 목록과 같은 조건으로 두 테이블의 개수를 따로 세어 더한다.
    private static final String COUNT_SQL = """
            select (select count(*)
                    from tbl_submission s
                    where :includeCompany
                      and s.user_id = :userId
                      and s.status <> 'CANCELED')
                 + (select count(*)
                    from tbl_practice_submission ps
                    where :includePractice
                      and ps.user_id = :userId)
            """;

    private static final RowMapper<SolutionHistoryItemResponse> ROW_MAPPER = (rs, rowNum) -> {
        String difficulty = rs.getString("difficulty");
        return new SolutionHistoryItemResponse(
                SolutionType.valueOf(rs.getString("type")),
                rs.getLong("submission_id"),
                rs.getLong("problem_id"),
                rs.getString("title"),
                rs.getString("status"),
                rs.getObject("activity_at", LocalDateTime.class),
                rs.getString("company_name"),
                rs.getBoolean("expired"),
                rs.getString("field_name"),
                difficulty == null ? null : Difficulty.valueOf(difficulty),
                rs.getObject("total_score", Integer.class),
                rs.getObject("passed", Boolean.class)
        );
    };

    private final NamedParameterJdbcTemplate jdbcTemplate;

    /**
     * 참여자의 풀이 내역을 최신순으로 한 페이지 조회
     *
     * @param userId 참여자 ID
     * @param type 실무나 연습만 볼 때 그 종류, null이면 둘 다
     * @param now 작성 중인 실무 풀이의 마감이 지났는지 판단할 기준 시각
     * @param offset 건너뛸 행 수 (페이지 번호 × 크기)
     * @param limit 가져올 행 수 (페이지 크기)
     * @return 풀이 내역 한 페이지
     * */
    public List<SolutionHistoryItemResponse> findPage(Long userId, SolutionType type, LocalDateTime now,
                                                      long offset, int limit) {
        MapSqlParameterSource params = baseParams(userId, type)
                .addValue("now", now)
                .addValue("offset", offset)
                .addValue("limit", limit);
        return jdbcTemplate.query(PAGE_SQL, params, ROW_MAPPER);
    }

    /**
     * 참여자의 풀이 내역 전체 개수
     *
     * @param userId 참여자 ID
     * @param type 실무나 연습만 셀 때 그 종류, null이면 둘 다
     * @return 전체 개수
     * */
    public long count(Long userId, SolutionType type) {
        Long total = jdbcTemplate.queryForObject(COUNT_SQL, baseParams(userId, type), Long.class);
        return total == null ? 0 : total;
    }

    private MapSqlParameterSource baseParams(Long userId, SolutionType type) {
        return new MapSqlParameterSource()
                .addValue("userId", userId)
                .addValue("includeCompany", type == null || type == SolutionType.COMPANY)
                .addValue("includePractice", type == null || type == SolutionType.PRACTICE);
    }
}
