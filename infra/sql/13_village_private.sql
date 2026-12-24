-- 내 마을 비공개 설정용 스키마 변경. 두 번 실행해도 괜찮다.
-- 기존 DB에는 이 파일만 실행하면 된다. 새 DB는 01~13을 순서대로 실행한다.
BEGIN;

-- 이미 있는 마을은 모두 공개로 시작한다
ALTER TABLE tbl_village ADD COLUMN IF NOT EXISTS is_private BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN tbl_village.is_private IS '비공개 여부. TRUE면 다른 회원이 구경할 수 없다';

COMMIT;
