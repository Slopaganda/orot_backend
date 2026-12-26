-- 챗봇이 검색할 글(이용 안내, 분야 소개, 모집 중인 실무 문제). 두 번 실행해도 괜찮다.
-- 기존 DB에는 이 파일만 실행하면 된다. 새 DB는 01~16을 순서대로 실행한다.
-- pgvector 확장이 필요하다. 로컬은 pgvector/pgvector:pg17 이미지라 바로 켤 수 있다.
-- JPA 엔티티가 없는 테이블이라, 실행하지 않아도 서버는 켜지고 챗봇 검색만 되지 않는다.
BEGIN;

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS tbl_chatbot_document (
    -- Spring AI PgVectorStore가 정한 이름이라 바꿀 수 없다
    id         UUID         PRIMARY KEY,
    content    TEXT         NOT NULL,
    metadata   JSON         NOT NULL,
    embedding  VECTOR(1536) NOT NULL
);

-- 글이 수백 개 이하라 전체를 비교해도 빠르다. 근사 검색 인덱스는 수만 개가 넘으면 추가한다.

COMMENT ON TABLE tbl_chatbot_document IS '챗봇이 검색할 글. 서버가 1분마다 원본과 맞춘다';
COMMENT ON COLUMN tbl_chatbot_document.id IS '글 종류와 원본으로 만든 고정 UUID. 같은 원본은 늘 같은 행을 쓴다';
COMMENT ON COLUMN tbl_chatbot_document.content IS '검색할 글. 평가 기준과 비공개 문제의 상황·요구사항은 넣지 않는다';
COMMENT ON COLUMN tbl_chatbot_document.metadata IS 'type(GUIDE, FIELD, PROBLEM), title, problemId(PROBLEM만), hash(내용이 바뀌었는지 확인)';
COMMENT ON COLUMN tbl_chatbot_document.embedding IS '글의 뜻을 숫자로 바꾼 값. OpenAI text-embedding-3-small 기준 1536개';

COMMIT;
