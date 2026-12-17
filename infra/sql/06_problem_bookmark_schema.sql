-- 참여자의 관심 문제(북마크). 02_problem_schema.sql, 01_auth_schema.sql을 먼저 실행한다.
BEGIN;

CREATE TABLE tbl_problem_bookmark (
    bookmark_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      BIGINT    NOT NULL REFERENCES tbl_user (user_id),
    problem_id   BIGINT    NOT NULL REFERENCES tbl_problem (problem_id) ON DELETE CASCADE,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, problem_id)
);

COMMENT ON TABLE tbl_problem_bookmark IS '참여자가 담아 둔 관심 문제. 기업에는 내려주지 않는다';
COMMENT ON COLUMN tbl_problem_bookmark.created_at IS '관심 문제로 담은 시각';

COMMIT;
