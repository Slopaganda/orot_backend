-- 참여자 알림(EVAL-004 평가 결과). 01_auth_schema.sql, 04_company_solution_schema.sql을 먼저 실행한다.
BEGIN;

CREATE TABLE tbl_notification (
    notification_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT      NOT NULL REFERENCES tbl_user (user_id),
    submission_id   BIGINT      NOT NULL REFERENCES tbl_submission (submission_id),
    type            VARCHAR(30) NOT NULL CHECK (type IN ('EVALUATION_PASSED', 'EVALUATION_FAILED')),
    read_at         TIMESTAMP,
    created_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 평가 결과 알림은 풀이마다 하나다.
CREATE UNIQUE INDEX uq_notification_evaluation ON tbl_notification (submission_id)
    WHERE type IN ('EVALUATION_PASSED', 'EVALUATION_FAILED');
CREATE INDEX idx_notification_user ON tbl_notification (user_id, notification_id DESC);

COMMENT ON TABLE tbl_notification IS '참여자에게 보여 줄 알림. 기업에는 내려주지 않는다';
COMMENT ON COLUMN tbl_notification.type IS 'EVALUATION_FAILED는 기준 미달이다. 평가 오류(tbl_evaluation.status = FAILED)는 알리지 않는다';
COMMENT ON COLUMN tbl_notification.read_at IS '처음 읽은 시각. NULL이면 읽지 않은 알림';

COMMIT;
