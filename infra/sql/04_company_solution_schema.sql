BEGIN;

CREATE TABLE tbl_submission (
    submission_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    problem_id     BIGINT      NOT NULL REFERENCES tbl_problem (problem_id),
    user_id        BIGINT      NOT NULL REFERENCES tbl_user (user_id),
    anonymous_no   VARCHAR(20) UNIQUE,
    content        TEXT,
    ai_usage       TEXT,
    status         VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','SUBMITTED','EVALUATING','FAILED','PASSED','EXPIRED','CANCELED')),
    deadline_at    TIMESTAMP   NOT NULL,
    submitted_at   TIMESTAMP,
    created_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- 문제당 살아 있는 풀이는 1개. 취소(CANCELED)한 풀이는 남겨 두고, 다시 참여하면 새 행을 만든다(SUB-005).
CREATE UNIQUE INDEX uq_submission_problem_user_active ON tbl_submission (problem_id, user_id)
    WHERE status <> 'CANCELED';
CREATE INDEX idx_submission_user ON tbl_submission (user_id);
CREATE INDEX idx_submission_problem_status ON tbl_submission (problem_id, status);

CREATE TABLE tbl_submission_file (
    submission_file_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    submission_id       BIGINT       NOT NULL REFERENCES tbl_submission (submission_id),
    original_name       VARCHAR(255) NOT NULL,
    stored_path         VARCHAR(500) NOT NULL UNIQUE,
    content_type        VARCHAR(100),
    file_size           BIGINT       NOT NULL
);
CREATE INDEX idx_submission_file_submission_id ON tbl_submission_file (submission_id);

CREATE TABLE tbl_evaluation (
    evaluation_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    submission_id  BIGINT      NOT NULL UNIQUE REFERENCES tbl_submission (submission_id),
    status         VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','DONE','FAILED','INVALID')),
    passed         BOOLEAN,
    summary        TEXT,       -- 기업용 상세 요약
    participant_feedback TEXT, -- 참여자용 짧은 피드백
    details        JSONB,      -- 항목별 판정(필수·탈락 항목, 인용, 이유) 또는 부적합 사유
    model_name     VARCHAR(100),
    retry_count    INTEGER     NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
    requeued       BOOLEAN     NOT NULL DEFAULT FALSE, -- 관리자가 재시도한 평가인지(TRUE면 자동 재시도 안 함)
    evaluated_at   TIMESTAMP,
    created_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_evaluation_status ON tbl_evaluation (status);

COMMIT;
