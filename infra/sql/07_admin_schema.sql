-- 관리자 기능용 스키마 변경.
-- 기존 DB에는 이 파일만 실행하면 된다. 새 DB는 01~07을 순서대로 실행한다.
BEGIN;

-- 관리자 비활성화 상태(SUSPENDED) 추가. INACTIVE는 탈퇴로 그대로 둔다.
ALTER TABLE tbl_member DROP CONSTRAINT IF EXISTS tbl_member_status_check;
ALTER TABLE tbl_member ADD CONSTRAINT ck_member_status
    CHECK (status IN ('ACTIVE', 'SUSPENDED', 'INACTIVE'));

-- 기업 승인·반려 사유 (500자 이내)
ALTER TABLE tbl_company ADD COLUMN processed_reason TEXT
    CHECK (char_length(processed_reason) <= 500);
COMMENT ON COLUMN tbl_company.processed_reason IS '승인 또는 반려 사유, 500자 이내';

COMMIT;