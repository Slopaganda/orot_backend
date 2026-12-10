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
                                updated_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                UNIQUE (problem_id, user_id)
);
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
                                summary        TEXT,
                                model_name     VARCHAR(100),
                                retry_count    INTEGER     NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
                                evaluated_at   TIMESTAMP,
                                created_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_evaluation_status ON tbl_evaluation (status);

COMMIT;