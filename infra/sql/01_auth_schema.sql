CREATE TABLE  tbl_member (
  member_id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  email       VARCHAR(100) NOT NULL UNIQUE,
  password    VARCHAR(100) NOT NULL,
  role        VARCHAR(20)  NOT NULL DEFAULT 'USER'
              CHECK (role IN ('USER', 'COMPANY', 'ADMIN')),
  status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
              CHECK (status IN ('ACTIVE', 'INACTIVE')),
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE tbl_user (
  user_id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  member_id  BIGINT      NOT NULL UNIQUE REFERENCES tbl_member (member_id),
  nickname   VARCHAR(20) NOT NULL UNIQUE,
  is_agreed  BOOLEAN     DEFAULT TRUE,
  agreed_at  TIMESTAMP   DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE tbl_company (
  company_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  member_id        BIGINT       NOT NULL UNIQUE REFERENCES tbl_member (member_id),
  company_name     VARCHAR(50)  NOT NULL,
  introduction     TEXT,
  industry         VARCHAR(30),
  image_url        VARCHAR(500),
  business_number  VARCHAR(10)  NOT NULL UNIQUE,
  process_status   VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                   CHECK (process_status IN ('PENDING', 'APPROVED', 'REJECTED')),
  processed_at     TIMESTAMP
);

COMMENT ON COLUMN tbl_member.email IS '이메일, 로그인 아이디';
COMMENT ON COLUMN tbl_member.password IS '비밀번호, BCrypt 해시';
COMMENT ON COLUMN tbl_user.nickname IS '닉네임, 기업에는 비공개';
COMMENT ON COLUMN tbl_company.business_number IS '사업자등록번호, 하이픈 없이 숫자 10자리';

SELECT table_name FROM information_schema.tables
WHERE table_schema = 'public' ORDER BY table_name;


INSERT INTO tbl_member (email, password, role)
VALUES ('test@test.com', 'x', 'HACKER');

TRUNCATE tbl_member RESTART IDENTITY CASCADE;

SELECT count(*) FROM tbl_member;