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
  estimated_minutes    INTEGER      CHECK (estimated_minutes > 0),
  pass_score           NUMERIC(3,1) NOT NULL CHECK (pass_score BETWEEN 0 AND 10),
  status               VARCHAR(20)  NOT NULL
                       CHECK (status IN ('NEEDS_CHECK', 'PUBLISHED')),
  check_reason         TEXT,
  created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK ((status = 'PUBLISHED' AND check_reason IS NULL)
         OR (status = 'NEEDS_CHECK' AND check_reason IS NOT NULL))
);

CREATE INDEX idx_practice_problem_draw ON tbl_practice_problem (field_id, difficulty, status);

COMMENT ON COLUMN tbl_practice_problem.situation IS '문제 상황, 상황·과제·자료(숫자 포함)를 담는다';
COMMENT ON COLUMN tbl_practice_problem.requirement IS '제출물 형식과 필수 포함 내용';
COMMENT ON COLUMN tbl_practice_problem.intent IS '출제 의도, 참여자에게 보여 주지 않는다(PRAC-003)';
COMMENT ON COLUMN tbl_practice_problem.formula IS 'LLM이 적은 자료 속 숫자 관계 계산식, 한 줄에 하나. 코드가 직접 계산해 자료 값과 맞는지 본다(PRAC-002)';
COMMENT ON COLUMN tbl_practice_problem.estimated_minutes IS '예상 소요 시간(분), 안내용이며 시간 제한은 없다';
COMMENT ON COLUMN tbl_practice_problem.pass_score IS '통과 기준 점수, 10점 만점 중 이 점수 이상이면 통과';
COMMENT ON COLUMN tbl_practice_problem.status IS 'NEEDS_CHECK는 검수 실패로 공개하지 않는다, PUBLISHED만 출제한다';
COMMENT ON COLUMN tbl_practice_problem.check_reason IS 'NEEDS_CHECK 사유(의도와 자료 불일치, 계산 결과 불일치, 전제와 숫자 불일치), PUBLISHED면 NULL';

CREATE TABLE tbl_practice_criteria (
  practice_criteria_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  practice_problem_id   BIGINT      NOT NULL
                        REFERENCES tbl_practice_problem (practice_problem_id) ON DELETE CASCADE,
  item_type             VARCHAR(10) NOT NULL CHECK (item_type IN ('FIND', 'JUDGE')),
  item                  TEXT        NOT NULL,
  expected_value        VARCHAR(200),
  max_score             INTEGER     NOT NULL CHECK (max_score BETWEEN 1 AND 10),
  CHECK ((item_type = 'FIND' AND expected_value IS NOT NULL)
         OR (item_type = 'JUDGE' AND expected_value IS NULL))
);

CREATE INDEX idx_practice_criteria_problem_id ON tbl_practice_criteria (practice_problem_id);

COMMENT ON COLUMN tbl_practice_criteria.item_type IS 'FIND: 자료에 심어 둔 핵심 값을 찾았는지, JUDGE: 원인 설명·해결 방법 결정·이후 계획';
COMMENT ON COLUMN tbl_practice_criteria.item IS '항목별 평가 기준, 참여자에게 보여 준다';
COMMENT ON COLUMN tbl_practice_criteria.expected_value IS 'FIND 항목의 핵심 값, 문제 자료에 실제로 있어야 한다. 참여자에게 보여 주지 않는다. JUDGE면 NULL';
COMMENT ON COLUMN tbl_practice_criteria.max_score IS '항목별 배점, 한 문제의 합계는 10점(생성 시 코드로 검증)';

CREATE TABLE tbl_practice_submission (
  practice_submission_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  practice_problem_id     BIGINT       NOT NULL REFERENCES tbl_practice_problem (practice_problem_id),
  user_id                 BIGINT       NOT NULL REFERENCES tbl_user (user_id),
  content                 TEXT         NOT NULL CHECK (content ~ '[^[:space:]]'),
  status                  VARCHAR(20)  NOT NULL DEFAULT 'EVALUATING'
                          CHECK (status IN ('EVALUATING', 'DONE', 'FAILED')),
  total_score             NUMERIC(3,1) CHECK (total_score BETWEEN 0 AND 10),
  summary                 TEXT,
  passed                  BOOLEAN,
  evaluated_at            TIMESTAMP,
  created_at              TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK (status <> 'DONE'
         OR (total_score IS NOT NULL AND summary IS NOT NULL
             AND passed IS NOT NULL AND evaluated_at IS NOT NULL))
);

CREATE INDEX idx_practice_submission_user ON tbl_practice_submission (user_id, created_at);
CREATE INDEX idx_practice_submission_problem ON tbl_practice_submission (practice_problem_id);

COMMENT ON COLUMN tbl_practice_submission.user_id IS '개인회원ID, 다시 풀기 때는 새 행을 만들고 이전 이력은 남긴다(PRAC-007)';
COMMENT ON COLUMN tbl_practice_submission.content IS '답안(Markdown), 빈 답안은 받지 않는다';
COMMENT ON COLUMN tbl_practice_submission.status IS 'EVALUATING: 채점 중, DONE: 채점 완료, FAILED: 채점 실패';
COMMENT ON COLUMN tbl_practice_submission.total_score IS '총점, 10점 만점 0.5점 단위, 채점 완료 전 NULL';
COMMENT ON COLUMN tbl_practice_submission.passed IS '총점이 문제의 통과 기준 점수 이상이면 TRUE, 채점 완료 전 NULL';
COMMENT ON COLUMN tbl_practice_submission.created_at IS '제출 시각';

CREATE TABLE tbl_practice_score (
  practice_score_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  practice_submission_id  BIGINT       NOT NULL
                          REFERENCES tbl_practice_submission (practice_submission_id) ON DELETE CASCADE,
  practice_criteria_id    BIGINT       NOT NULL REFERENCES tbl_practice_criteria (practice_criteria_id),
  verdict                 VARCHAR(10)  NOT NULL CHECK (verdict IN ('MET', 'PARTIAL', 'NONE')),
  score                   NUMERIC(3,1) NOT NULL CHECK (score BETWEEN 0 AND 10),
  reason                  TEXT         NOT NULL,
  UNIQUE (practice_submission_id, practice_criteria_id)
);

COMMENT ON TABLE tbl_practice_score IS '연습 풀이의 평가 항목별 채점 결과(PRAC-005)';
COMMENT ON COLUMN tbl_practice_score.verdict IS '최종 판정. MET(충족 1), PARTIAL(부분 0.5), NONE(없음 0). FIND 항목은 답안에 핵심 값이 없으면 LLM 판정과 관계없이 NONE';
COMMENT ON COLUMN tbl_practice_score.score IS '판정 값 × 항목 배점, 코드가 계산한다';
COMMENT ON COLUMN tbl_practice_score.reason IS '판정 근거, 참여자에게 보여 준다';
