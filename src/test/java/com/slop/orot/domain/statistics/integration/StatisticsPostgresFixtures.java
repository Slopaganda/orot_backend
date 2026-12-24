package com.slop.orot.domain.statistics.integration;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StatisticsPostgresFixtures {

    private static final LocalDateTime SUBMITTED = LocalDateTime.of(2026, 12, 23, 12, 0);
    private final JdbcTemplate jdbc;
    final List<Long> fields;

    StatisticsPostgresFixtures(DataSource source) {
        jdbc = new JdbcTemplate(source);
        String database = URI.create(StatisticsPostgresTestSupport.testUrl().substring(5)).getPath().substring(1);
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo(database);
        fields = jdbc.queryForList("select field_id from tbl_field order by field_id", Long.class);
        assertThat(fields).hasSize(6);
    }

    static StatisticsPostgresFixtures connect() {
        return new StatisticsPostgresFixtures(new DriverManagerDataSource(StatisticsPostgresTestSupport.testUrl(),
                System.getenv("STATISTICS_IT_DB_USER"), System.getenv("STATISTICS_IT_DB_PASSWORD")));
    }

    void reset() {
        jdbc.execute("alter table tbl_competency_history drop constraint if exists statistics_it_reject_history");
        jdbc.execute("alter table tbl_competency drop constraint if exists statistics_it_reject_user");
        jdbc.execute("truncate table tbl_member, tbl_practice_problem restart identity cascade");
    }

    UserFixture user() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long member = jdbc.queryForObject("insert into tbl_member(email,password,role) values (?,?,'USER') returning member_id",
                Long.class, suffix + "@statistics.invalid", "unused-integration-password");
        long user = jdbc.queryForObject("insert into tbl_user(member_id,nickname) values (?,?) returning user_id",
                Long.class, member, "it_" + suffix);
        return new UserFixture(member, user);
    }

    PracticeFixture practice(UserFixture user, boolean correctAnswer) {
        long problem = jdbc.queryForObject("""
                insert into tbl_practice_problem(field_id,difficulty,title,situation,requirement,intent,formula,
                    estimated_minutes,pass_score,status) values (?,'BEGINNER','통합 검증','상황','요구','의도','x=42',1,60,'PUBLISHED')
                returning practice_problem_id
                """, Long.class, fields.getFirst());
        long criteria = jdbc.queryForObject("insert into tbl_practice_criteria(practice_problem_id,item_type,item,expected_value,max_score) "
                + "values (?,'FIND','값을 찾았는가','42',100) returning practice_criteria_id", Long.class, problem);
        long submission = jdbc.queryForObject("insert into tbl_practice_submission(practice_problem_id,user_id,content,created_at) "
                + "values (?,?,?,?) returning practice_submission_id", Long.class, problem, user.userId(),
                correctAnswer ? "정답은 42입니다." : "정답을 찾지 못했습니다.", SUBMITTED);
        return new PracticeFixture(submission, criteria);
    }

    void completedPractice(UserFixture user) {
        PracticeFixture practice = practice(user, true);
        jdbc.update("update tbl_practice_submission set status='DONE',total_score=100,passed=true,summary='검증 총평',evaluated_at=? "
                + "where practice_submission_id=?", SUBMITTED, practice.submissionId());
    }

    long companyEvaluation(UserFixture user) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long member = jdbc.queryForObject("insert into tbl_member(email,password,role) values (?,?,'COMPANY') returning member_id",
                Long.class, suffix + "@company.invalid", "unused-integration-password");
        long company = jdbc.queryForObject("insert into tbl_company(member_id,company_name,business_number) values (?,?,?) returning company_id",
                Long.class, member, "검증 기업", String.format("%010d", member));
        long problem = jdbc.queryForObject("""
                insert into tbl_problem(company_id,title,situation,requirement,criteria,status,deadline_at)
                values (?,'검증 문제','상황','요구','기준','CLOSED',?) returning problem_id
                """, Long.class, company, SUBMITTED);
        for (Long field : fields.subList(0, 2)) {
            jdbc.update("insert into tbl_problem_field(problem_id,field_id) values (?,?)", problem, field);
        }
        long submission = jdbc.queryForObject("""
                insert into tbl_submission(problem_id,user_id,content,status,deadline_at,submitted_at)
                values (?,?,'검증 답안','EVALUATING',?,?) returning submission_id
                """, Long.class, problem, user.userId(), SUBMITTED, SUBMITTED);
        return jdbc.queryForObject("insert into tbl_evaluation(submission_id) values (?) returning evaluation_id", Long.class, submission);
    }

    int competencyCount(UserFixture user) {
        return jdbc.queryForObject("select count(*) from tbl_competency where user_id=?", Integer.class, user.userId());
    }

    int historyCount(UserFixture user) {
        return jdbc.queryForObject("select count(*) from tbl_competency_history h join tbl_competency c "
                + "on c.competency_id=h.competency_id where c.user_id=?", Integer.class, user.userId());
    }

    int proficiency(UserFixture user) {
        return jdbc.queryForObject("select coalesce(sum(proficiency_score),0) from tbl_competency where user_id=?",
                Integer.class, user.userId());
    }

    void assertScore(UserFixture user, long field, int proficiency, int interest) {
        Map<String, Object> row = jdbc.queryForMap("select proficiency_score, interest_score from tbl_competency where user_id=? and field_id=?",
                user.userId(), field);
        assertThat(row.get("proficiency_score")).isEqualTo(proficiency);
        assertThat(row.get("interest_score")).isEqualTo(interest);
    }

    void rejectHistory() {
        jdbc.execute("alter table tbl_competency_history add constraint statistics_it_reject_history check (false) not valid");
    }

    void allowHistory() {
        jdbc.execute("alter table tbl_competency_history drop constraint statistics_it_reject_history");
    }

    record UserFixture(long memberId, long userId) { }
    record PracticeFixture(long submissionId, long criteriaId) { }
}
