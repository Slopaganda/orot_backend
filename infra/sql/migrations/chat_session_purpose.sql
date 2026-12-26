-- 이미 17번으로 대화 테이블을 만든 DB에 새 백엔드 배포 전에 실행한다.
-- 기존 대화·메시지 보존. 기존 대화는 AUTO로 시작한다. 재실행 가능.
BEGIN;
ALTER TABLE tbl_chat_session
    ADD COLUMN IF NOT EXISTS purpose VARCHAR(20) NOT NULL DEFAULT 'AUTO';
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'tbl_chat_session'::regclass
                   AND conname = 'chk_chat_session_purpose') THEN
        ALTER TABLE tbl_chat_session ADD CONSTRAINT chk_chat_session_purpose
            CHECK (purpose IN ('AUTO', 'GUIDE', 'PROBLEM', 'FIELD'));
    END IF;
END $$;
COMMENT ON COLUMN tbl_chat_session.purpose IS 'AUTO: 목적 확인, GUIDE: 이용 안내, PROBLEM: 문제 찾기, FIELD: 분야 상담';
COMMIT;
SELECT column_name, data_type, column_default, is_nullable
FROM information_schema.columns
WHERE table_schema = current_schema() AND table_name = 'tbl_chat_session' AND column_name = 'purpose';
