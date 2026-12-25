package com.slop.orot.domain.headhunt.repository;

import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.headhunt.dto.TalentSort;
import com.slop.orot.domain.headhunt.entity.OfferStatus;
import com.slop.orot.domain.headhunt.entity.SolutionType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// 어떤 풀이를 기업에 보여 주는지는 이 파일의 SOLUTIONS_CTE에서만 정한다.
// 구직자 목록, 인재 목록, 인재 상세, 추천이 모두 이 조건을 같이 써서 한 곳만 다르게 보이는 일이 없다.
@Repository
@RequiredArgsConstructor
public class HeadhuntSolutionRepository {

    // 구직자 본인. 제안 받기를 꺼도 자기 풀이는 볼 수 있다.
    private static final String MYSELF = "select user_id from tbl_user where user_id = :userId";

    // 기업이 볼 수 있는 구직자. 제안 받기를 켰고 활동 중인 회원이다. userId가 null이면 모두 읽는다.
    private static final String OPEN_USERS = """
            select u.user_id
            from tbl_user u
            join tbl_member m on m.member_id = u.member_id
            where u.is_headhunt_open
              and m.status = 'ACTIVE'
              and (cast(:userId as bigint) is null or u.user_id = :userId)
            """;

    // 숨김은 문제마다 판단한다. 숨긴 뒤에 같은 문제를 다시 풀어도 새 풀이가 기업에 보이지 않는다.
    // %s에는 사용자 입력이 아니라 위의 고정 문자열(MYSELF, OPEN_USERS)만 넣는다.
    private static final String SOLUTIONS_CTE = """
            with targets as (%s),
            practices as (
                -- 같은 연습 문제를 여러 번 통과했으면 점수가 가장 높은 풀이 하나만 남긴다
                select distinct on (s.user_id, s.practice_problem_id) s.*
                from tbl_practice_submission s
                join targets t on t.user_id = s.user_id
                where s.status = 'DONE' and s.passed
                order by s.user_id, s.practice_problem_id, s.total_score desc, s.practice_submission_id desc
            ),
            solutions as (
                select 'PRACTICE' as solution_type,
                       s.practice_submission_id as solution_id,
                       s.user_id,
                       p.title,
                       array[f.field_id] as field_ids,
                       array[f.field_name] as field_names,
                       p.difficulty,
                       cast(null as varchar) as company_name,
                       s.total_score,
                       s.created_at as submitted_at,
                       cast(null as timestamp) as deadline_at,
                       s.evaluated_at as passed_at,
                       true as passed,
                       true as opened,
                       exists (select 1
                               from tbl_headhunt_hidden_solution h
                               join tbl_practice_submission hs on hs.practice_submission_id = h.practice_submission_id
                               where h.user_id = s.user_id
                                 and hs.practice_problem_id = s.practice_problem_id) as hidden
                from practices s
                join tbl_practice_problem p on p.practice_problem_id = s.practice_problem_id
                join tbl_field f on f.field_id = p.field_id
                union all
                -- 제한 시간이 없는 공개 문제만 보여 준다. 마감이나 평가를 기다리는 풀이는 미리 숨길 수 있게 본인에게만 보여 준다
                select 'SUBMISSION',
                       s.submission_id,
                       s.user_id,
                       p.title,
                       array(select pf.field_id from tbl_problem_field pf
                             where pf.problem_id = p.problem_id order by pf.problem_field_id),
                       array(select f.field_name from tbl_problem_field pf
                             join tbl_field f on f.field_id = pf.field_id
                             where pf.problem_id = p.problem_id order by pf.problem_field_id),
                       null,
                       c.company_name,
                       null,
                       s.submitted_at,
                       p.deadline_at,
                       coalesce(e.evaluated_at, s.submitted_at),
                       s.status = 'PASSED',
                       s.status = 'PASSED' and p.status = 'CLOSED',
                       exists (select 1
                               from tbl_headhunt_hidden_solution h
                               join tbl_submission hs on hs.submission_id = h.submission_id
                               where h.user_id = s.user_id
                                 and hs.problem_id = s.problem_id)
                from tbl_submission s
                join targets t on t.user_id = s.user_id
                join tbl_problem p on p.problem_id = s.problem_id
                join tbl_company c on c.company_id = p.company_id
                left join tbl_evaluation e on e.submission_id = s.submission_id
                where p.time_limit_minutes is null
                  and p.status in ('OPEN', 'CLOSED')
                  and s.status in ('SUBMITTED', 'EVALUATING', 'PASSED')
            )
            """;

    private static final String MY_SOLUTIONS_CTE = SOLUTIONS_CTE.formatted(MYSELF);

    // 기업에 보이는 풀이로만 인재별 통과 수, 평균, 최근 통과일을 센다. fieldId가 있으면 그 분야의 풀이로만 센다.
    private static final String TALENTS_CTE = SOLUTIONS_CTE.formatted(OPEN_USERS) + """
            , visible_solutions as (
                select * from solutions where opened and not hidden
            ),
            talents as (
                select user_id,
                       count(*) filter (where solution_type = 'PRACTICE') as practice_count,
                       cast(round(avg(total_score)) as integer) as average_score,
                       count(*) filter (where solution_type = 'SUBMISSION') as submission_count,
                       max(passed_at) as last_passed_at
                from visible_solutions
                where cast(:fieldId as bigint) is null or :fieldId = any(field_ids)
                group by user_id
            )
            """;

    // 조건과 정렬에는 사용자 입력이 아니라 아래 메서드의 고정 문자열만 넣는다.
    private static final String TALENT_SQL = TALENTS_CTE + """
            select t.*,
                   u.nickname,
                   array(select f.field_name from tbl_field f
                         where exists (select 1 from visible_solutions v
                                       where v.user_id = t.user_id and f.field_id = any(v.field_ids))
                         order by f.field_id) as field_names,
                   (select case when o.status = 'PENDING' and o.created_at < :expireBefore then 'EXPIRED'
                                else o.status end
                    from tbl_headhunt_offer o
                    where o.company_id = :companyId and o.user_id = t.user_id
                    order by o.created_at desc, o.offer_id desc
                    limit 1) as offer_status
            from talents t
            join tbl_user u on u.user_id = t.user_id
            where %s
            order by %s
            limit :limit offset :offset
            """;

    private static final String IN_USERS = "t.user_id in (:userIds)";

    private static final String NEVER_OFFERED = """
            not exists (select 1 from tbl_headhunt_offer o
                        where o.company_id = :companyId and o.user_id = t.user_id)
            """;

    private static final RowMapper<SolutionRow> SOLUTION_MAPPER = (rs, rowNum) -> new SolutionRow(
            SolutionType.valueOf(rs.getString("solution_type")),
            rs.getLong("solution_id"),
            rs.getString("title"),
            stringList(rs, "field_names"),
            rs.getString("difficulty") == null ? null : Difficulty.valueOf(rs.getString("difficulty")),
            rs.getString("company_name"),
            rs.getObject("total_score", Integer.class),
            rs.getObject("submitted_at", LocalDateTime.class),
            rs.getObject("deadline_at", LocalDateTime.class),
            rs.getBoolean("passed"),
            rs.getBoolean("hidden"),
            rs.getBoolean("opened") && !rs.getBoolean("hidden"));

    private static final RowMapper<TalentRow> TALENT_MAPPER = (rs, rowNum) -> new TalentRow(
            rs.getLong("user_id"),
            rs.getString("nickname"),
            stringList(rs, "field_names"),
            rs.getInt("practice_count"),
            rs.getObject("average_score", Integer.class),
            rs.getInt("submission_count"),
            rs.getObject("last_passed_at", LocalDateTime.class),
            rs.getString("offer_status") == null ? null : OfferStatus.valueOf(rs.getString("offer_status")));

    private final NamedParameterJdbcTemplate jdbcTemplate;

    // [HEAD-007] 내가 숨기거나 보여 줄 수 있는 풀이를 최근에 낸 것부터 모두 읽는다. 제안 받기를 꺼도 읽는다.
    public List<SolutionRow> findMine(Long userId) {
        return jdbcTemplate.query(MY_SOLUTIONS_CTE + """
                select * from solutions
                order by submitted_at desc, solution_type, solution_id desc
                """, new MapSqlParameterSource("userId", userId), SOLUTION_MAPPER);
    }

    // [HEAD-003] 지금 기업에 보이는 풀이를 최근에 낸 것부터 읽는다. 볼 수 없는 구직자면 빈 목록.
    public List<SolutionRow> findVisible(Long userId) {
        return jdbcTemplate.query(SOLUTIONS_CTE.formatted(OPEN_USERS) + """
                select * from solutions
                where opened and not hidden
                order by submitted_at desc, solution_type, solution_id desc
                """, new MapSqlParameterSource("userId", userId), SOLUTION_MAPPER);
    }

    // [HEAD-002] 기업이 볼 수 있는 구직자의 ID와 닉네임. 닉네임으로 찾을 때 쓴다.
    public Map<Long, String> findOpenNicknames() {
        Map<Long, String> nicknames = new HashMap<>();
        jdbcTemplate.query("select user_id, nickname from tbl_user where user_id in (" + OPEN_USERS + ")",
                new MapSqlParameterSource("userId", null),
                rs -> { nicknames.put(rs.getLong("user_id"), rs.getString("nickname")); });
        return nicknames;
    }

    /**
     * [HEAD-002] 인재를 정렬해서 한 페이지 읽는다.
     *
     * @param companyId    보고 있는 기업 ID
     * @param userIds      이 인재들 중에서만 읽는다. null이면 모두 읽고, 빈 목록은 넘기지 않는다
     * @param fieldId      분야 ID, null이면 전체
     * @param sort         정렬
     * @param expireBefore 이 시각보다 먼저 보낸 답변 대기 제안은 만료로 본다
     * @param offset       건너뛸 행 수 (페이지 번호 × 크기)
     * @param limit        가져올 행 수 (페이지 크기)
     * @return 보여 줄 풀이가 하나라도 있는 인재 한 페이지
     */
    public List<TalentRow> findTalents(Long companyId, List<Long> userIds, Long fieldId, TalentSort sort,
                                       LocalDateTime expireBefore, long offset, int limit) {
        return queryTalents(userIds == null ? "true" : IN_USERS, orderOf(sort),
                talentParams(companyId, null, fieldId, expireBefore, offset, limit).addValue("userIds", userIds));
    }

    public long countTalents(List<Long> userIds, Long fieldId) {
        return jdbcTemplate.queryForObject(
                TALENTS_CTE + "select count(*) from talents t where " + (userIds == null ? "true" : IN_USERS),
                new MapSqlParameterSource()
                        .addValue("userId", null)
                        .addValue("userIds", userIds)
                        .addValue("fieldId", fieldId),
                Long.class);
    }

    // [HEAD-003] 인재 한 명. 제안 받기를 껐거나 활동하지 않거나 보여 줄 풀이가 없으면 빈 값.
    public Optional<TalentRow> findTalent(Long companyId, Long userId, LocalDateTime expireBefore) {
        return queryTalents("true", "t.user_id",
                talentParams(companyId, userId, null, expireBefore, 0, 1)).stream().findFirst();
    }

    // [HEAD-008] 이 기업이 제안을 보낸 적 없는 인재를 통과 문제 수, 평균 점수 순으로 읽는다.
    public List<TalentRow> findRecommended(Long companyId, Long fieldId, LocalDateTime expireBefore, int limit) {
        return queryTalents(NEVER_OFFERED,
                "t.practice_count + t.submission_count desc, t.average_score desc nulls last, t.last_passed_at desc, t.user_id desc",
                talentParams(companyId, null, fieldId, expireBefore, 0, limit));
    }

    // [HEAD-008] 이 기업이 가장 많이 낸 분야의 ID. 임시 저장은 세지 않는다. 낸 문제가 없으면 빈 값.
    public Optional<Long> findMostPostedFieldId(Long companyId) {
        return jdbcTemplate.queryForList("""
                select pf.field_id
                from tbl_problem p
                join tbl_problem_field pf on pf.problem_id = p.problem_id
                where p.company_id = :companyId and p.status <> 'DRAFT'
                group by pf.field_id
                order by count(*) desc, pf.field_id
                limit 1
                """, new MapSqlParameterSource("companyId", companyId), Long.class).stream().findFirst();
    }

    private List<TalentRow> queryTalents(String where, String orderBy, MapSqlParameterSource params) {
        return jdbcTemplate.query(TALENT_SQL.formatted(where, orderBy), params, TALENT_MAPPER);
    }

    private static MapSqlParameterSource talentParams(Long companyId, Long userId, Long fieldId,
                                                      LocalDateTime expireBefore, long offset, int limit) {
        return new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("userId", userId)
                .addValue("fieldId", fieldId)
                .addValue("expireBefore", expireBefore)
                .addValue("offset", offset)
                .addValue("limit", limit);
    }

    // 값이 같으면 최근에 통과한 인재가 먼저 온다.
    private static String orderOf(TalentSort sort) {
        String tieBreak = "t.last_passed_at desc, t.user_id desc";
        return switch (sort) {
            case RECENT -> tieBreak;
            case PRACTICE_COUNT -> "t.practice_count desc, " + tieBreak;
            case SUBMISSION_COUNT -> "t.submission_count desc, " + tieBreak;
            case AVERAGE_SCORE -> "t.average_score desc nulls last, " + tieBreak;
        };
    }

    private static List<String> stringList(ResultSet rs, String column) throws SQLException {
        return List.of((String[]) rs.getArray(column).getArray());
    }
}
