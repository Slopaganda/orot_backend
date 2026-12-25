-- 소셜 로그인(구글, 카카오, 네이버, 깃허브)용 스키마 변경. 두 번 실행해도 괜찮다.
-- 기존 DB에는 이 파일만 실행하면 된다. 새 DB는 01~15를 순서대로 실행한다.
BEGIN;

-- 소셜로 가입한 회원은 비밀번호가 없다.
ALTER TABLE tbl_member ALTER COLUMN password DROP NOT NULL;

COMMENT ON COLUMN tbl_member.password IS '비밀번호, BCrypt 해시. 소셜로만 가입한 회원은 NULL';

CREATE TABLE IF NOT EXISTS tbl_social_account (
    social_account_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    member_id         BIGINT       NOT NULL REFERENCES tbl_member (member_id),
    provider          VARCHAR(20)  NOT NULL CHECK (provider IN ('GOOGLE', 'KAKAO', 'NAVER', 'GITHUB')),
    provider_user_id  VARCHAR(255) NOT NULL,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- 같은 소셜 계정은 한 회원에만 연결한다.
    CONSTRAINT uq_social_account_provider_user UNIQUE (provider, provider_user_id),
    -- 한 회원은 서비스마다 계정을 하나만 연결한다.
    CONSTRAINT uq_social_account_member_provider UNIQUE (member_id, provider)
);

COMMENT ON TABLE tbl_social_account IS '회원에 연결된 소셜 로그인 계정. 회원과 서비스마다 한 행';
COMMENT ON COLUMN tbl_social_account.provider_user_id IS '소셜 서비스가 준 고유 회원 ID. 이메일은 바뀔 수 있어 쓰지 않는다';

COMMIT;
