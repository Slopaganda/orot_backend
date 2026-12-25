-- 포지션 제안(HEAD). 01_auth_schema.sql ~ 04_company_solution_schema.sql을 먼저 실행한다.
BEGIN;

-- 이미 있는 회원은 모두 꺼진 상태로 시작한다
ALTER TABLE tbl_user ADD COLUMN is_headhunt_open BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN tbl_user.is_headhunt_open IS '기업에게 포지션 제안 받기 설정. TRUE면 닉네임과 통과한 풀이가 승인된 기업에 보인다';
COMMENT ON COLUMN tbl_user.nickname IS '닉네임. 포지션 제안 받기를 켠 회원만 기업에 보인다';

CREATE TABLE tbl_headhunt_offer (
    offer_id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    company_id       BIGINT       NOT NULL REFERENCES tbl_company (company_id),
    user_id          BIGINT       NOT NULL REFERENCES tbl_user (user_id),
    field_id         BIGINT       NOT NULL REFERENCES tbl_field (field_id),
    position_name    VARCHAR(50)  NOT NULL,
    employment_type  VARCHAR(20)  NOT NULL
                     CHECK (employment_type IN ('FULL_TIME', 'CONTRACT', 'INTERN', 'FREELANCE')),
    location         VARCHAR(50)  NOT NULL,
    message          VARCHAR(500) NOT NULL,
    provided_email   VARCHAR(255),
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                     CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELED', 'EXPIRED')),
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    responded_at     TIMESTAMP,
    -- 수락한 제안에만 이메일이 있고, 수락하거나 거절한 제안에만 답한 시각이 있다
    CHECK ((status = 'ACCEPTED') = (provided_email IS NOT NULL)),
    CHECK ((status IN ('ACCEPTED', 'REJECTED')) = (responded_at IS NOT NULL))
);

CREATE INDEX idx_headhunt_offer_user ON tbl_headhunt_offer (user_id, created_at);
CREATE INDEX idx_headhunt_offer_company ON tbl_headhunt_offer (company_id, user_id, created_at);
CREATE INDEX idx_headhunt_offer_pending ON tbl_headhunt_offer (created_at) WHERE status = 'PENDING';

COMMENT ON TABLE tbl_headhunt_offer IS '기업이 개인회원에게 보낸 포지션 제안. 한 기업이 같은 회원에게 여러 번 보낼 수 있다';
COMMENT ON COLUMN tbl_headhunt_offer.employment_type IS 'FULL_TIME 정규직, CONTRACT 계약직, INTERN 인턴, FREELANCE 프리랜서';
COMMENT ON COLUMN tbl_headhunt_offer.provided_email IS '수락할 때의 이메일. 제안한 기업에만 보여 준다. 수락하지 않았으면 NULL';
COMMENT ON COLUMN tbl_headhunt_offer.status IS 'PENDING 답변 대기, ACCEPTED 수락, REJECTED 거절, CANCELED 기업이 취소, EXPIRED 7일 동안 답이 없어 만료';
COMMENT ON COLUMN tbl_headhunt_offer.created_at IS '보낸 시각. 답변 기한은 보낸 날에서 7일 뒤 밤 12시까지로 계산한다';
COMMENT ON COLUMN tbl_headhunt_offer.responded_at IS '수락하거나 거절한 시각. 취소와 만료는 NULL';

CREATE TABLE tbl_headhunt_hidden_solution (
    hidden_id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id                 BIGINT NOT NULL REFERENCES tbl_user (user_id),
    submission_id           BIGINT UNIQUE REFERENCES tbl_submission (submission_id),
    practice_submission_id  BIGINT UNIQUE REFERENCES tbl_practice_submission (practice_submission_id),
    -- 실무 풀이와 연습 풀이 중 하나만 채운다
    CHECK ((submission_id IS NULL) <> (practice_submission_id IS NULL))
);

CREATE INDEX idx_headhunt_hidden_solution_user ON tbl_headhunt_hidden_solution (user_id);

COMMENT ON TABLE tbl_headhunt_hidden_solution IS '개인회원이 기업에 숨긴 풀이. 숨기면 같은 문제에 낸 다른 풀이도 보이지 않는다';

COMMIT;
