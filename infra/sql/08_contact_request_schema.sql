-- 기업의 연락처 요청(MATCH-003). 01_auth_schema.sql, 04_company_solution_schema.sql을 먼저 실행한다.
BEGIN;

CREATE TABLE tbl_contact_request (
    contact_request_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    company_id         BIGINT       NOT NULL REFERENCES tbl_company (company_id),
    submission_id      BIGINT       NOT NULL REFERENCES tbl_submission (submission_id),
    status             VARCHAR(20)  NOT NULL CHECK (status IN ('PROVIDED', 'DENIED')),
    provided_email     VARCHAR(100),
    request_count      SMALLINT     NOT NULL DEFAULT 1 CHECK (request_count BETWEEN 1 AND 2),
    requested_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_requested_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_contact_request_company_submission UNIQUE (company_id, submission_id),
    -- PROVIDED면 이메일이 꼭 있고, DENIED면 이메일이 없다.
    CONSTRAINT ck_contact_request_email CHECK ((status = 'PROVIDED') = (provided_email IS NOT NULL))
);

CREATE INDEX idx_contact_request_submission ON tbl_contact_request (submission_id);

COMMENT ON TABLE tbl_contact_request IS '기업이 통과 풀이의 참여자에게 한 연락처 요청. 기업과 풀이마다 한 행';
COMMENT ON COLUMN tbl_contact_request.provided_email IS 'PROVIDED일 때 요청 시점의 tbl_member.email. 나중에 동의를 철회해도 그대로 둔다';
COMMENT ON COLUMN tbl_contact_request.request_count IS '요청 횟수. 거절되면 7일 뒤 한 번 더 요청할 수 있다';
COMMENT ON COLUMN tbl_contact_request.last_requested_at IS '마지막 요청 시각. 재요청 기간은 이 값으로 계산한다';

COMMIT;
