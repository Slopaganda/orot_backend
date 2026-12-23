-- 분야별 역량 및 AI 성장 요약(STAT). 01_auth_schema.sql과 02_problem_schema.sql을 먼저 실행한다.
BEGIN;

-- 사용자별 현재 분야 역량. 첫 정상 평가 때 해당 분야의 행을 만든다.
CREATE TABLE tbl_competency (
    competency_id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id           BIGINT    NOT NULL REFERENCES tbl_user (user_id),
    field_id          BIGINT    NOT NULL REFERENCES tbl_field (field_id),
    proficiency_score INTEGER   NOT NULL DEFAULT 0 CHECK (proficiency_score >= 0),
    interest_score    INTEGER   NOT NULL DEFAULT 0 CHECK (interest_score BETWEEN 0 AND 100),
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, field_id)
);

COMMENT ON TABLE tbl_competency IS '개인회원의 분야별 현재 역량';
COMMENT ON COLUMN tbl_competency.proficiency_score IS '내부 누적 숙련도. 화면에는 100으로 나눈 값(최대 100점)을 표시한다';
COMMENT ON COLUMN tbl_competency.interest_score IS '분야별 누적 관심도, 0~100점';
COMMENT ON COLUMN tbl_competency.created_at IS '분야별 역량이 최초 생성된 시각';
COMMENT ON COLUMN tbl_competency.updated_at IS '역량 점수가 마지막으로 변경된 시각';

-- 역량이 최초 생성되거나 점수가 바뀌었을 때 변경 후 점수를 기록한다.
CREATE TABLE tbl_competency_history (
    history_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    competency_id     BIGINT    NOT NULL REFERENCES tbl_competency (competency_id),
    proficiency_score INTEGER   NOT NULL CHECK (proficiency_score >= 0),
    interest_score    INTEGER   NOT NULL CHECK (interest_score BETWEEN 0 AND 100),
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_competency_history_lookup
    ON tbl_competency_history (competency_id, created_at);

COMMENT ON TABLE tbl_competency_history IS '분야별 역량이 생성되거나 변경될 때 저장하는 점수 이력';
COMMENT ON COLUMN tbl_competency_history.proficiency_score IS '변경 후 내부 누적 숙련도';
COMMENT ON COLUMN tbl_competency_history.interest_score IS '변경 후 관심도, 0~100점';

-- 사용자별 최신 AI 성장 요약 한 건만 보관한다.
CREATE TABLE tbl_growth_summary (
    summary_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT    NOT NULL UNIQUE REFERENCES tbl_user (user_id),
    summary         TEXT      NOT NULL,
    evaluated_count INTEGER   NOT NULL CHECK (evaluated_count >= 0),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE tbl_growth_summary IS '개인회원의 최신 AI 성장 요약';
COMMENT ON COLUMN tbl_growth_summary.summary IS 'AI가 생성한 자연어 성장 요약(Markdown)';
COMMENT ON COLUMN tbl_growth_summary.evaluated_count IS '성장 요약 생성 당시 누적 정상 평가 완료 횟수';
COMMENT ON COLUMN tbl_growth_summary.created_at IS '마지막 AI 성장 요약 생성 시각. 재생성 성공 시 갱신한다';

COMMIT;
