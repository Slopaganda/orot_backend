package com.slop.orot.domain.answerreview.repository;

import com.slop.orot.domain.answerreview.dto.AnswerReviewSort;
import com.slop.orot.domain.answerreview.dto.ReviewFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * [MATCH-001] 내 기업의 마감 문제마다 제출·통과·평가 중·연락처 요청 수를 한 번에 센다.
 *
 * 문제마다 개수를 따로 세면 N+1이 되고, 집계한 값(통과 수, 남은 연락 수)으로 정렬한 뒤 페이지로 잘라야 해서 SQL로 직접 조회한다.
 * 개수는 칼럼으로 저장하지 않고 조회할 때 센다. 풀이 조건은 idx_submission_problem_status를 탄다.
 * 연락처 요청은 기업·풀이마다 한 행(UNIQUE)이라 풀이와 같이 이어 붙여도 풀이 개수가 늘지 않는다.
 * */
@Repository
@RequiredArgsConstructor
public class AnswerReviewStatsRepository {

    // problemId가 null이면 내 기업의 마감 문제 전체, 있으면 그 문제 하나만 센다.
    private static final String STATS_CTE = """
            with stats as (
                select p.problem_id,
                       p.title,
                       p.status,
                       p.deadline_at,
                       count(s.submission_id) filter (where s.status in ('SUBMITTED', 'EVALUATING', 'FAILED', 'PASSED')) as submission_count,
                       count(s.submission_id) filter (where s.status = 'PASSED')                                   as pass_count,
                       count(s.submission_id) filter (where s.status in ('SUBMITTED', 'EVALUATING'))                as evaluating_count,
                       count(cr.contact_request_id)                                                                as contact_count
                from tbl_problem p
                left join tbl_submission s on s.problem_id = p.problem_id
                left join tbl_contact_request cr on cr.submission_id = s.submission_id and cr.company_id = p.company_id
                where p.company_id = :companyId
                  and p.status = 'CLOSED'
                  and (cast(:problemId as bigint) is null or p.problem_id = cast(:problemId as bigint))
                group by p.problem_id
            )
            """;

    // 필터와 정렬 조각은 사용자 입력이 아니라 아래 switch의 고정 문자열만 넣는다.
    private static final String PAGE_SQL = STATS_CTE + """
            select * from stats
            where %s
            order by %s
            limit :limit offset :offset
            """;

    private static final String TOTALS_SQL = STATS_CTE + """
            select count(*)                                                                as all_count,
                   count(*) filter (where evaluating_count = 0)                            as reviewable_count,
                   count(*) filter (where evaluating_count > 0)                            as evaluating_problems,
                   coalesce(sum(pass_count) filter (where evaluating_count = 0), 0)                 as pass_total,
                   coalesce(sum(pass_count - contact_count) filter (where evaluating_count = 0), 0) as uncontacted_total
            from stats
            """;

    private static final String FIELD_SQL = """
            select pf.problem_id, f.field_name
            from tbl_problem_field pf
            join tbl_field f on f.field_id = pf.field_id
            where pf.problem_id in (:problemIds)
            order by pf.problem_field_id
            """;

    private static final RowMapper<ProblemReviewStats> STATS_MAPPER = (rs, rowNum) -> new ProblemReviewStats(
            rs.getLong("problem_id"),
            rs.getString("title"),
            rs.getString("status"),
            rs.getObject("deadline_at", LocalDateTime.class),
            rs.getLong("submission_count"),
            rs.getLong("pass_count"),
            rs.getLong("evaluating_count"),
            rs.getLong("contact_count"));

    private final NamedParameterJdbcTemplate jdbcTemplate;

    /**
     * 내 기업의 마감 문제를 필터·정렬해서 한 페이지 조회
     *
     * @param companyId 기업 ID
     * @param filter    상태 필터
     * @param sort      정렬
     * @param offset    건너뛸 행 수 (페이지 번호 × 크기)
     * @param limit     가져올 행 수 (페이지 크기)
     * @return 문제별 집계 한 페이지
     * */
    public List<ProblemReviewStats> findPage(Long companyId, ReviewFilter filter, AnswerReviewSort sort,
                                             long offset, int limit) {
        MapSqlParameterSource params = baseParams(companyId, null)
                .addValue("offset", offset)
                .addValue("limit", limit);
        return jdbcTemplate.query(PAGE_SQL.formatted(whereOf(filter), orderOf(sort)), params, STATS_MAPPER);
    }

    /**
     * @param companyId 기업 ID
     * @return 내 기업의 마감 문제 전체 집계
     * */
    public ReviewTotals findTotals(Long companyId) {
        return jdbcTemplate.queryForObject(TOTALS_SQL, baseParams(companyId, null), (rs, rowNum) -> new ReviewTotals(
                rs.getLong("all_count"),
                rs.getLong("reviewable_count"),
                rs.getLong("evaluating_problems"),
                rs.getLong("pass_total"),
                rs.getLong("uncontacted_total")));
    }

    /**
     * @param companyId 기업 ID
     * @param problemId 문제 ID
     * @return 내 기업의 마감 문제면 그 집계, 아니면 빈 값
     * */
    public Optional<ProblemReviewStats> findOne(Long companyId, Long problemId) {
        return jdbcTemplate.query(STATS_CTE + "select * from stats", baseParams(companyId, problemId), STATS_MAPPER)
                .stream().findFirst();
    }

    /**
     * 여러 문제의 분야 이름을 한 번에 읽는다. 목록에서 N+1을 막는다.
     *
     * @param problemIds 문제 ID 목록
     * @return 문제 ID별 분야 이름. 분야가 없는 문제는 맵에 없다.
     * */
    public Map<Long, List<String>> findFieldNames(Collection<Long> problemIds) {
        Map<Long, List<String>> result = new LinkedHashMap<>();
        if (problemIds.isEmpty()) {
            return result;
        }
        jdbcTemplate.query(FIELD_SQL, new MapSqlParameterSource("problemIds", problemIds), (RowCallbackHandler) rs -> {
            result.computeIfAbsent(rs.getLong("problem_id"), id -> new ArrayList<>())
                    .add(rs.getString("field_name"));
        });
        return result;
    }

    private static MapSqlParameterSource baseParams(Long companyId, Long problemId) {
        return new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("problemId", problemId);
    }

    private static String whereOf(ReviewFilter filter) {
        return switch (filter) {
            case ALL -> "true";
            case REVIEWABLE -> "evaluating_count = 0";
            case EVALUATING -> "evaluating_count > 0";
        };
    }

    // 통과 수로 정렬할 때는 AI 평가 중인 문제(아직 통과 답안을 볼 수 없음)를 맨 아래로 보낸다.
    private static String orderOf(AnswerReviewSort sort) {
        String tieBreak = "deadline_at desc, problem_id desc";
        return switch (sort) {
            case NEW -> tieBreak;
            case OLD -> "deadline_at asc, problem_id desc";
            case PASS -> "(evaluating_count > 0) asc, pass_count desc, " + tieBreak;
            case LEFT -> "(evaluating_count > 0) asc, (pass_count - contact_count) desc, " + tieBreak;
        };
    }
}
