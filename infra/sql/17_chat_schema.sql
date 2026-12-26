-- 챗봇 대화 저장용 테이블. 두 번 실행해도 괜찮다.
-- 새 DB는 01~18을 순서대로 실행한다. 대화 제목 상태·일반 답변 횟수·출처 저장 컬럼을 포함한다.
BEGIN;

CREATE TABLE IF NOT EXISTS tbl_chat_session (
    chat_session_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT       NOT NULL REFERENCES tbl_user (user_id),
    title           VARCHAR(50)  NOT NULL,
    title_status    VARCHAR(20)  NOT NULL DEFAULT 'TEMPORARY',
    answer_count    INTEGER      NOT NULL DEFAULT 0,
    purpose         VARCHAR(20)  NOT NULL DEFAULT 'AUTO',
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_chat_session_title_status CHECK (title_status IN ('TEMPORARY', 'AUTO', 'MANUAL')),
    CONSTRAINT chk_chat_session_answer_count CHECK (answer_count >= 0),
    CONSTRAINT chk_chat_session_purpose CHECK (purpose IN ('AUTO', 'GUIDE', 'PROBLEM', 'FIELD', 'COMFORT'))
);

-- 내 대화방을 최신순으로 읽는다
CREATE INDEX IF NOT EXISTS idx_chat_session_user ON tbl_chat_session (user_id, chat_session_id DESC);

CREATE TABLE IF NOT EXISTS tbl_chat_message (
    chat_message_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    chat_session_id BIGINT       NOT NULL REFERENCES tbl_chat_session (chat_session_id) ON DELETE CASCADE,
    role            VARCHAR(20)  NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content         TEXT         NOT NULL,
    sources         JSONB        NOT NULL DEFAULT '[]'::jsonb,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_chat_message_sources_array CHECK (jsonb_typeof(sources) = 'array')
);

CREATE INDEX IF NOT EXISTS idx_chat_message_session ON tbl_chat_message (chat_session_id, chat_message_id);

COMMENT ON TABLE tbl_chat_session IS '참여자가 챗봇과 나눈 대화방. 회원 한 명이 여러 개를 가진다';
COMMENT ON COLUMN tbl_chat_session.title IS '처음에는 첫 질문, 일반 문답 3쌍 후 자동 제목. 직접 수정 가능';
COMMENT ON COLUMN tbl_chat_session.title_status IS 'TEMPORARY: 임시, AUTO: 자동 생성 완료, MANUAL: 직접 수정';
COMMENT ON COLUMN tbl_chat_session.answer_count IS '성공한 일반 질문·답변 횟수. 분야 상담 고정 문답 제외';
COMMENT ON COLUMN tbl_chat_session.purpose IS 'AUTO: 목적 확인, GUIDE: 이용 안내, PROBLEM: 문제 찾기, FIELD: 분야 상담, COMFORT: 위로';
COMMENT ON COLUMN tbl_chat_message.sources IS '답변 시점의 출처·추천 문제 스냅샷. type, title, problemId';
COMMENT ON TABLE tbl_chat_message IS '챗봇 대화의 메시지. 답변까지 받은 질문만 질문과 답변을 함께 저장한다';
COMMENT ON COLUMN tbl_chat_message.role IS 'USER: 참여자의 질문, ASSISTANT: 챗봇의 답변';

COMMIT;
