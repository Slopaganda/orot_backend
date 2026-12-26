-- 챗봇 대화 저장용 테이블. 두 번 실행해도 괜찮다.
-- 기존 DB에는 이 파일만 실행하면 된다. 새 DB는 01~17을 순서대로 실행한다.
BEGIN;

CREATE TABLE IF NOT EXISTS tbl_chat_session (
    chat_session_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT       NOT NULL REFERENCES tbl_user (user_id),
    title           VARCHAR(50)  NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 내 대화방을 최신순으로 읽는다
CREATE INDEX IF NOT EXISTS idx_chat_session_user ON tbl_chat_session (user_id, chat_session_id DESC);

CREATE TABLE IF NOT EXISTS tbl_chat_message (
    chat_message_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    chat_session_id BIGINT       NOT NULL REFERENCES tbl_chat_session (chat_session_id) ON DELETE CASCADE,
    role            VARCHAR(20)  NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content         TEXT         NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_chat_message_session ON tbl_chat_message (chat_session_id, chat_message_id);

COMMENT ON TABLE tbl_chat_session IS '참여자가 챗봇과 나눈 대화방. 회원 한 명이 여러 개를 가진다';
COMMENT ON COLUMN tbl_chat_session.title IS '첫 질문의 앞부분';
COMMENT ON TABLE tbl_chat_message IS '챗봇 대화의 메시지. 답변까지 받은 질문만 질문과 답변을 함께 저장한다';
COMMENT ON COLUMN tbl_chat_message.role IS 'USER: 참여자의 질문, ASSISTANT: 챗봇의 답변';

COMMIT;
