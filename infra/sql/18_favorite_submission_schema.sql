-- 기업이 담아 둔 관심 풀이. 04_company_solution_schema.sql을 먼저 실행한다.
-- 기존 DB에는 이 파일만 실행하면 된다. 새 DB는 01번부터 번호 순서대로 실행한다.
BEGIN;

CREATE TABLE tbl_favorite_submission (
    favorite_submission_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- 풀이는 문제를 낸 기업만 볼 수 있어 기업 ID를 따로 두지 않는다. 풀이마다 한 행만 둔다.
    submission_id          BIGINT    NOT NULL REFERENCES tbl_submission (submission_id) ON DELETE CASCADE,
    created_at             TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_favorite_submission_submission UNIQUE (submission_id)
);

COMMENT ON TABLE tbl_favorite_submission IS '기업이 자기 문제의 통과 풀이 중에서 담아 둔 관심 풀이. 참여자에게는 내려주지 않는다';
COMMENT ON COLUMN tbl_favorite_submission.created_at IS '관심 풀이로 담은 시각';

COMMIT;
