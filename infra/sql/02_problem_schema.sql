CREATE TABLE tbl_field (
  field_id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  field_name  VARCHAR(30) NOT NULL UNIQUE
);

CREATE TABLE tbl_problem (
  problem_id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  company_id          BIGINT       NOT NULL REFERENCES tbl_company (company_id),
  title               VARCHAR(200) NOT NULL,
  situation           TEXT,
  requirement         TEXT,
  criteria            TEXT,
  time_limit_minutes  INTEGER,
  status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                      CHECK (status IN ('DRAFT', 'OPEN', 'CLOSED', 'CANCELED', 'HIDDEN')),
  deadline_at         TIMESTAMP,
  published_at        TIMESTAMP,
  updated_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK (status IN ('DRAFT', 'CANCELED')
         OR (situation IS NOT NULL AND requirement IS NOT NULL
             AND criteria IS NOT NULL AND deadline_at IS NOT NULL))
);

CREATE TABLE tbl_problem_tag (
  problem_id  BIGINT      NOT NULL REFERENCES tbl_problem (problem_id) ON DELETE CASCADE,
  tag_name    VARCHAR(30) NOT NULL
);

CREATE INDEX idx_problem_tag_problem_id ON tbl_problem_tag (problem_id);

COMMENT ON COLUMN tbl_problem_tag.tag_name IS 'AI가 추출하고 기업이 확정한 기술 키워드';

CREATE TABLE tbl_problem_field (
  problem_field_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  problem_id        BIGINT NOT NULL REFERENCES tbl_problem (problem_id) ON DELETE CASCADE,
  field_id          BIGINT NOT NULL REFERENCES tbl_field (field_id),
  UNIQUE (problem_id, field_id)
);

COMMENT ON COLUMN tbl_problem.situation IS '문제 상황, 임시 저장 때는 NULL 가능, 게시 시 필수';
COMMENT ON COLUMN tbl_problem.requirement IS '문제 요구사항, 임시 저장 때는 NULL 가능, 게시 시 필수';
COMMENT ON COLUMN tbl_problem.criteria IS '기업이 자유롭게 작성, AI 1차 평가(통과 여부)에 사용, 임시 저장 때는 NULL 가능, 게시 시 필수';
COMMENT ON COLUMN tbl_problem.time_limit_minutes IS '풀이 제한 시간(분). NULL이면 공개 문제, 값이 있으면 비공개 문제';
COMMENT ON COLUMN tbl_problem.status IS 'HIDDEN은 이후 관리자가 숨길 때 사용';
COMMENT ON COLUMN tbl_problem.deadline_at IS '현재 시각 이후만 허용, 지나면 자동 마감, 임시 저장 때는 NULL 가능, 게시 시 필수';
COMMENT ON COLUMN tbl_problem.published_at IS '실제 게시 시각, DRAFT 상태에서는 NULL';

INSERT INTO tbl_field (field_name) VALUES
  ('백엔드'), ('프론트엔드'), ('데이터'), ('AI'), ('DevOps'), ('보안');
