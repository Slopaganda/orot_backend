-- 임시 저장 문제 삭제용 스키마 변경.
-- 기존 DB에는 이 파일만 실행하면 된다. 새 DB는 01~12를 순서대로 실행한다.
BEGIN;

-- 임시 저장 문제는 내용이 비어 있을 수 있어서, 삭제(CANCELED)해도 빈 값을 허용한다.
ALTER TABLE tbl_problem DROP CONSTRAINT IF EXISTS tbl_problem_check;
ALTER TABLE tbl_problem ADD CONSTRAINT tbl_problem_check
    CHECK (status IN ('DRAFT', 'CANCELED')
           OR (situation IS NOT NULL AND requirement IS NOT NULL
               AND criteria IS NOT NULL AND deadline_at IS NOT NULL));

COMMIT;
