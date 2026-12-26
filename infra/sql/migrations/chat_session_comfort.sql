-- 대화방 목적에 COMFORT(위로)를 추가한다. chat_session_purpose.sql 다음에, 새 백엔드 배포 전에 실행한다.
-- 허용 값만 늘리므로 기존 대화는 그대로다. 재실행 가능.
BEGIN;
ALTER TABLE tbl_chat_session DROP CONSTRAINT IF EXISTS chk_chat_session_purpose;
ALTER TABLE tbl_chat_session ADD CONSTRAINT chk_chat_session_purpose
    CHECK (purpose IN ('AUTO', 'GUIDE', 'PROBLEM', 'FIELD', 'COMFORT'));
COMMENT ON COLUMN tbl_chat_session.purpose IS 'AUTO: 목적 확인, GUIDE: 이용 안내, PROBLEM: 문제 찾기, FIELD: 분야 상담, COMFORT: 위로';
COMMIT;
