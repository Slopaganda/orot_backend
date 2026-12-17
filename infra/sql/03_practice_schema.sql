-- 한 번에 적용한다. 중간에 실패하면 전부 취소되어 다시 실행할 수 있다
BEGIN;

CREATE TABLE tbl_practice_problem (
  practice_problem_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  field_id             BIGINT       NOT NULL REFERENCES tbl_field (field_id),
  difficulty           VARCHAR(20)  NOT NULL
                       CHECK (difficulty IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
  title                VARCHAR(200) NOT NULL,
  situation            TEXT         NOT NULL,
  requirement          TEXT         NOT NULL,
  intent               TEXT         NOT NULL,
  formula              TEXT         NOT NULL,
  estimated_minutes    INTEGER      NOT NULL CHECK (estimated_minutes > 0),
  pass_score           INTEGER      NOT NULL CHECK (pass_score BETWEEN 0 AND 100),
  status               VARCHAR(20)  NOT NULL DEFAULT 'PUBLISHED'
                       CHECK (status IN ('PUBLISHED', 'NEEDS_CHECK')),
  check_reason         TEXT,
  created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK ((status = 'PUBLISHED' AND check_reason IS NULL)
         OR (status = 'NEEDS_CHECK' AND check_reason IS NOT NULL))
);

CREATE INDEX idx_practice_problem_pick ON tbl_practice_problem (field_id, difficulty, status);

COMMENT ON COLUMN tbl_practice_problem.situation IS '문제 상황, 상황·과제·자료 등 포함';
COMMENT ON COLUMN tbl_practice_problem.requirement IS '제출물 형식과 필수 포함 내용';
COMMENT ON COLUMN tbl_practice_problem.intent IS '출제 의도, 참여자에게 비공개, 출제 전 검사와 채점에 사용';
COMMENT ON COLUMN tbl_practice_problem.formula IS '자료 속 숫자 관계 계산식, 한 줄에 하나, 출제 전 검사에 사용';
COMMENT ON COLUMN tbl_practice_problem.estimated_minutes IS '예상 소요 시간(분), 안내용이며 시간 제한은 없다';
COMMENT ON COLUMN tbl_practice_problem.pass_score IS '통과 기준 점수, 100점 만점 중 이 점수 이상이면 통과';
COMMENT ON COLUMN tbl_practice_problem.status IS '출제 전 검사에 걸리거나 신고가 쌓이면 NEEDS_CHECK';
COMMENT ON COLUMN tbl_practice_problem.check_reason IS 'NEEDS_CHECK가 된 이유, PUBLISHED면 NULL';

CREATE TABLE tbl_practice_criteria (
  practice_criteria_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  practice_problem_id   BIGINT       NOT NULL
                        REFERENCES tbl_practice_problem (practice_problem_id) ON DELETE CASCADE,
  item_type             VARCHAR(20)  NOT NULL CHECK (item_type IN ('FIND', 'JUDGE')),
  item                  TEXT         NOT NULL,
  expected_value        VARCHAR(200),
  conditions            JSONB,
  max_score             INTEGER      NOT NULL CHECK (max_score BETWEEN 1 AND 100),
  CHECK ((item_type = 'FIND' AND expected_value IS NOT NULL AND conditions IS NULL)
         OR (item_type = 'JUDGE' AND expected_value IS NULL AND conditions IS NOT NULL
             AND CASE WHEN jsonb_typeof(conditions) = 'array'
                      THEN jsonb_array_length(conditions) BETWEEN 2 AND 5
                      ELSE FALSE END))
);

CREATE INDEX idx_practice_criteria_problem ON tbl_practice_criteria (practice_problem_id);

COMMENT ON COLUMN tbl_practice_criteria.item_type IS 'FIND: 정답 값 대조, JUDGE: 조건별 판정';
COMMENT ON COLUMN tbl_practice_criteria.item IS '평가 기준, 참여자에게 공개';
COMMENT ON COLUMN tbl_practice_criteria.expected_value IS 'FIND 항목의 정답 값 하나, 비공개, JUDGE면 NULL';
COMMENT ON COLUMN tbl_practice_criteria.conditions IS 'JUDGE 항목의 채점 조건 문자열 배열 2~5개, 배열 순서가 조건 번호, 비공개, FIND면 NULL. PUBLISHED 뒤에는 바꾸지 않는다';
COMMENT ON COLUMN tbl_practice_criteria.max_score IS '배점, 한 문제 합계 100점(코드로 검증)';

CREATE TABLE tbl_practice_submission (
  practice_submission_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  practice_problem_id     BIGINT      NOT NULL REFERENCES tbl_practice_problem (practice_problem_id),
  user_id                 BIGINT      NOT NULL REFERENCES tbl_user (user_id),
  content                 TEXT        NOT NULL,
  status                  VARCHAR(20) NOT NULL DEFAULT 'EVALUATING'
                          CHECK (status IN ('EVALUATING', 'DONE', 'FAILED')),
  total_score             INTEGER     CHECK (total_score BETWEEN 0 AND 100),
  summary                 TEXT,
  passed                  BOOLEAN,
  evaluated_at            TIMESTAMP,
  created_at              TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK (status <> 'DONE'
         OR (total_score IS NOT NULL AND summary IS NOT NULL
             AND passed IS NOT NULL AND evaluated_at IS NOT NULL))
);

CREATE INDEX idx_practice_submission_user ON tbl_practice_submission (user_id, created_at);

COMMENT ON COLUMN tbl_practice_submission.user_id IS '개인회원ID, 다시 풀기 때는 새 행을 만든다';
COMMENT ON COLUMN tbl_practice_submission.content IS '답안(Markdown)';
COMMENT ON COLUMN tbl_practice_submission.total_score IS '총점, 항목 점수의 합, 평가 전 NULL';
COMMENT ON COLUMN tbl_practice_submission.summary IS '총평, 부족한 점과 개선 방향';
COMMENT ON COLUMN tbl_practice_submission.passed IS '총점이 통과 기준 점수 이상이면 TRUE, 평가 전 NULL';
COMMENT ON COLUMN tbl_practice_submission.created_at IS '제출 시각';

CREATE TABLE tbl_practice_score (
  practice_score_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  practice_submission_id  BIGINT      NOT NULL
                          REFERENCES tbl_practice_submission (practice_submission_id) ON DELETE CASCADE,
  practice_criteria_id    BIGINT      NOT NULL REFERENCES tbl_practice_criteria (practice_criteria_id),
  verdict                 VARCHAR(20) NOT NULL CHECK (verdict IN ('MET', 'PARTIAL', 'NONE')),
  score                   INTEGER     NOT NULL CHECK (score >= 0),
  checks                  JSONB,
  reason                  TEXT        NOT NULL,
  UNIQUE (practice_submission_id, practice_criteria_id)
);

COMMENT ON TABLE tbl_practice_score IS '연습 풀이의 평가 항목별 채점 결과';
COMMENT ON COLUMN tbl_practice_score.verdict IS '판정, FIND 항목은 MET, NONE만';
COMMENT ON COLUMN tbl_practice_score.score IS 'JUDGE는 배점 × 충족 수 ÷ 조건 수(반올림), FIND는 배점 또는 0. 서버 코드가 계산한다';
COMMENT ON COLUMN tbl_practice_score.checks IS 'JUDGE 항목의 조건별 결과 [{"no":1,"met":true,"evidence":["답안 인용"]}], 평가 기준 conditions와 개수·순서가 같다, FIND면 NULL';
COMMENT ON COLUMN tbl_practice_score.reason IS '판정 근거, 참여자에게 공개';

COMMIT;
