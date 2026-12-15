-- 연습 문제 시드 데이터: 분야(6) × 난이도(3)별 공개(PUBLISHED) 연습 문제와 평가 기준표
-- 02_problem_schema.sql(tbl_field)과 03_practice_schema.sql을 먼저 실행한 뒤 실행한다.
-- 분야는 field_id 숫자가 아니라 field_name으로 찾으므로 DB마다 field_id가 달라도 된다.
-- 같은 분야·난이도·제목의 문제가 이미 있으면 건너뛰므로 여러 번 실행해도 중복으로 들어가지 않는다.
-- 문제는 서버의 문제 생성 기능(PRAC-001)으로 만들고 형식 검증과 검수(PRAC-002)를 통과한 것만 담았다.
-- 한 번에 적용한다. 중간에 실패하면 전부 취소되어 다시 실행할 수 있다
BEGIN;

-- 분야 6개가 없으면 아무것도 넣지 않고 멈춘다 (02_problem_schema.sql을 먼저 실행해야 한다)
DO $$
BEGIN
  IF (SELECT count(*) FROM tbl_field
      WHERE field_name IN ('백엔드', '프론트엔드', '데이터', 'AI', 'DevOps', '보안')) <> 6 THEN
    RAISE EXCEPTION '분야(tbl_field) 6개가 없습니다. 02_problem_schema.sql을 먼저 실행하세요.';
  END IF;
END $$;

-- ===== 백엔드 / 초급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '배송비 무료 기준 적용 오류 확인',
    '■ 상황
직원 26명이 일하는 반찬 정기 배송 회사입니다. 안내에는 일정 금액 이상 주문하면 배송비가 무료라고 되어 있는데, 기준을 넘겼는데도 배송비가 붙었다는 고객 문의가 이번 달에 19건 들어왔습니다. 백엔드 담당자가 배송비 계산 코드를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 배송비 계산 코드
// shipping/FeeCalculator.java (2026-05-25 배포)
int calculate(int orderAmount) {
    if (orderAmount > 40000) {
        return 0;
    }
    return 3500;
}

■ 자료 2. 배송비 안내 문구
[배송 안내]

- 40,000원 이상 주문하면 배송비가 무료입니다.
- 그 밖의 주문은 배송비 3,500원이 붙습니다.
- 제주와 섬 지역은 추가 배송비가 있습니다.

■ 자료 3. 문의 주문 사례
[배송비 문의 주문 사례]

주문 번호 | 주문 금액 | 붙은 배송비
B-22871 | 40,000 | 3,500
B-22904 | 40,000 | 3,500
B-23015 | 41,200 | 0',
    '자료를 검토해 배송비가 잘못 붙는 조건을 정리하고, 코드를 어떻게 고칠지와 이미 배송비를 낸 고객에 대한 조치를 적은 글을 작성하세요.',
    '- 코드는 기준 금액을 넘어야 무료로 처리해 정확히 기준 금액인 주문에는 배송비가 붙습니다. (자료: "if (orderAmount > 40000) {")
- 기준 금액과 같은 주문에 배송비가 붙은 사례입니다. (자료: "B-22871 | 40,000 | 3,500")',
    '40,000 = 40,000
41,200 > 40,000',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '배송비 무료 기준 적용 오류 확인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '문의 사례에서 배송비가 잘못 붙은 주문의 주문 금액을 찾았는가', '40,000', NULL, 25),
    ('JUDGE', '배송비가 잘못 붙는 조건을 자료 근거로 설명했는가', NULL, '["코드의 비교 조건을 인용한다", "안내 문구의 이상이라는 표현과 견준다", "기준 금액과 같은 주문의 사례를 든다"]', 30),
    ('JUDGE', '코드를 어떻게 고칠지 정했는가', NULL, '["기준 금액과 같은 주문도 무료가 되게 조건을 바꾼다", "기준 금액 바로 아래와 같은 금액, 바로 위의 주문으로 확인한다"]', 25),
    ('JUDGE', '이미 배송비를 낸 고객에 대한 조치를 적었는가', NULL, '["해당 주문을 찾아 배송비를 돌려준다", "문의하지 않은 고객도 포함한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '예약 알림 문자 발송 시각 오류 점검',
    '■ 상황
직원 18명이 일하는 미용실 예약 앱 회사입니다. 예약 하루 전에 보내는 알림 문자가 한밤중에 온다는 고객 불만이 이번 주에 12건 들어왔습니다. 백엔드 담당자가 알림 발송 설정을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 알림 발송 배치 설정
# reminder-batch/config.yml (2026-06-01 수정)
job: day-before-reminder
cron: "0 21 * * *"
timezone: UTC
message-template: reminder-v2

■ 자료 2. 알림 운영 정책
[예약 알림 운영 정책]

- 예약 하루 전 오후 9시에 알림 문자를 보냅니다.
- 시각은 한국 시간 기준입니다.
- 오후 9시 30분부터 오전 8시 사이에는 문자를 보내지 않습니다.

■ 자료 3. 문자 발송 기록
[알림 문자 발송 기록, 한국 시간]

발송일 | 발송 시각 | 발송 건수
6월 9일 | 06:00 | 1,420
6월 10일 | 06:00 | 1,388
6월 11일 | 06:00 | 1,451',
    '자료를 검토해 알림 문자가 정책과 다른 시각에 나가는 원인을 정리하고, 설정을 어떻게 고칠지 적은 글을 작성하세요.',
    '- 배치의 시간대가 한국 시간이 아니어서 설정한 시각보다 9시간 늦게 발송됩니다. (자료: "timezone: UTC")
- 발송 기록의 시각이 정책의 발송 시각과 다르고 문자를 보내지 않는 시간대에 들어 있습니다. (자료: "6월 9일 | 06:00 | 1,420")',
    '21 + 9 = 30',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '예약 알림 문자 발송 시각 오류 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '발송 기록에서 알림 문자가 실제로 나간 시각을 찾았는가', '06:00', NULL, 25),
    ('JUDGE', '알림이 엉뚱한 시각에 나가는 원인을 설명했는가', NULL, '["배치의 시간대 설정을 인용한다", "설정한 시각에 시차를 더해 실제 발송 시각을 계산한다"]', 30),
    ('JUDGE', '설정을 어떻게 고칠지 정했는가', NULL, '["시간대를 한국 시간으로 바꾸거나 시각을 시차만큼 조정한다", "고친 뒤 발송 기록으로 확인한다"]', 25),
    ('JUDGE', '정책 위반 여부를 짚었는가', NULL, '["문자를 보내지 않는 시간대에 발송되었다는 점을 적는다", "영향을 받은 발송 건수를 든다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '회원 등급 산정 결과 급증 원인 점검',
    '■ 상황
회원 5만 명인 직원 32명 규모의 원두 정기 배송 회사입니다. 매달 1일 새벽에 지난달 구매 금액으로 회원 등급을 다시 매깁니다. 이번 달 우수 회원에게 주는 무료 배송 혜택 비용이 갑자기 늘어 백엔드 담당자가 아래 자료를 모았습니다.

■ 자료 1. 등급 산정 배치 설정
# grade-batch/config.yml (2026-05-28 수정)
schedule: "0 3 1 * *"
vip:
  min-monthly-amount: 30,000
  benefit: free_shipping
basic:
  min-monthly-amount: 0

■ 자료 2. 등급 산정 결과 요약
[회원 등급 산정 결과]

산정 월 | 우수 회원 수 | 일반 회원 수
5월 | 412 | 49,300
6월 | 4,120 | 45,600

■ 자료 3. 회원 등급 운영 정책
[회원 등급 운영 정책]

- 지난달 구매 금액이 300,000원 이상인 회원을 우수 회원으로 정합니다.
- 우수 회원에게는 한 달 동안 무료 배송 혜택을 줍니다.
- 기준 금액을 바꿀 때는 마케팅팀 승인을 받습니다.',
    '자료를 검토해 우수 회원 수가 갑자기 늘어난 원인을 정리하고, 이번 달 등급을 어떻게 바로잡을지 제안하는 보고서를 작성하세요.',
    '- 우수 회원 기준 금액이 정책보다 한 자리 적게 설정되어 기준을 넘는 회원이 크게 늘었습니다. (자료: "min-monthly-amount: 30,000")
- 우수 회원 수가 지난달의 열 배가 되었습니다. (자료: "6월 | 4,120 | 45,600")',
    '30,000 != 300,000
300,000 / 30,000 = 10
4,120 / 412 = 10
4,120 > 412',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '회원 등급 산정 결과 급증 원인 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배치 설정에 적힌 우수 회원 기준 금액을 찾았는가', '30,000', NULL, 25),
    ('JUDGE', '우수 회원 수가 늘어난 원인을 자료 근거로 설명했는가', NULL, '["설정의 기준 금액과 정책의 기준 금액을 나란히 인용한다", "두 달의 우수 회원 수를 견준다"]', 30),
    ('JUDGE', '이번 달 등급을 어떻게 바로잡을지 제안했는가', NULL, '["설정을 정책 값으로 고치고 등급을 다시 산정한다", "이미 혜택을 받은 회원을 어떻게 할지 판단을 적는다"]', 25),
    ('JUDGE', '재발 방지 방법을 적었는가', NULL, '["기준 금액을 바꿀 때 승인을 거치게 한다", "산정 결과가 지난달과 크게 다르면 알리는 장치를 제안한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '한정 수량 상품 재고 수량 대조 보고',
    '■ 상황
직원 21명이 일하는 수제 도자기 온라인 판매 회사입니다. 한정 수량으로 파는 찻잔 세트가 화면에는 재고가 남아 있다고 나오는데 창고에는 물건이 모자란다는 연락을 받았습니다. 백엔드 담당자가 재고 기록을 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 찻잔 세트 재고 변동 기록
[상품 C-204 재고 변동 기록, 2026-05-01 ~ 2026-05-03]

날짜 | 구분 | 수량
5월 1일 | 입고 | 500
5월 1일 | 판매 | 180
5월 2일 | 판매 | 150
5월 3일 | 판매 | 140

■ 자료 2. 상품 관리 화면 조회 결과
[상품 관리 화면, 2026-05-04 09:00 조회]

상품 번호: C-204
상품 이름: 봄빛 찻잔 세트
판매 상태: 판매 중
남은 재고: 50

■ 자료 3. 창고 실사 메모
[창고 실사 메모, 2026-05-04 오전]

- C-204 실제 수량을 세어 보니 재고 변동 기록으로 계산한 수량과 같았습니다.
- 5월 3일 저녁 주문 20건은 재고 차감이 실패했다는 오류 알림이 있었습니다.
- 화면 재고대로 팔면 물건이 모자랍니다.',
    '자료를 검토해 화면 재고와 실제 재고가 얼마나 다른지 계산하고, 원인으로 볼 수 있는 점과 오늘 할 조치를 정리한 글을 작성하세요.',
    '- 화면의 재고가 입고에서 판매를 뺀 수량보다 20개 많게 표시되어 있습니다. (자료: "남은 재고: 50")
- 차감에 실패한 주문 수가 화면 재고와 계산한 재고의 차이와 같습니다. (자료: "- 5월 3일 저녁 주문 20건은 재고 차감이 실패했다는 오류 알림이 있었습니다.")',
    '180 + 150 + 140 = 470
500 - 470 = 30
30 != 50
50 - 30 = 20',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '한정 수량 상품 재고 수량 대조 보고')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '상품 관리 화면에 표시된 남은 재고 수량을 찾았는가', '50', NULL, 25),
    ('JUDGE', '화면 재고와 실제 재고의 차이를 계산했는가', NULL, '["입고 수량에서 판매 수량 합계를 빼 실제 재고를 구한다", "화면 재고와 다름을 짚고 차이를 계산한다"]', 30),
    ('JUDGE', '원인으로 볼 수 있는 점을 자료에서 찾았는가', NULL, '["재고 차감이 실패한 주문 건수를 든다", "그 건수가 재고 차이와 같다는 점을 연결한다"]', 25),
    ('JUDGE', '오늘 할 조치를 정했는가', NULL, '["화면 재고를 실제 수량으로 바로잡는다", "차감에 실패한 주문을 다시 처리하거나 확인한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '주문 조회 응답 지연과 타임아웃 설정 검토',
    '■ 상황
하루 주문 9,000건을 처리하는 직원 28명 규모의 꽃 배달 서비스 회사입니다. 주문 조회 화면이 가끔 멈춘 것처럼 보인다는 고객 문의가 지난주에 17건 들어왔습니다. 백엔드 팀은 주문 조회가 배송 추적 서버를 호출하는 구간을 의심하고 아래 자료를 모았습니다.

■ 자료 1. 주문 서버 설정 파일
# order-api/application.yml (2026-04-02 배포)
delivery-client:
  base-url: http://tracking.internal:8080
  connect-timeout-ms: 500
  read-timeout-ms: 3000
  retry:
    max-attempts: 2
    backoff-ms: 200

■ 자료 2. 배송 추적 호출 로그
[order-api 외부 호출 로그, 2026-04-14 오후]

14:02:11 INFO tracking.call orderNo=F-88213 costMs=412 result=ok
14:02:37 WARN tracking.call orderNo=F-88240 costMs=2,840 result=ok
14:03:05 WARN tracking.call orderNo=F-88251 costMs=2,910 result=ok
14:03:44 INFO tracking.call orderNo=F-88266 costMs=388 result=ok
14:04:20 ERROR tracking.call orderNo=F-88270 costMs=3,004 result=timeout

■ 자료 3. 외부 연동 운영 기준
[외부 연동 운영 기준, 백엔드 팀 합의본]

- 화면 조회에 쓰는 외부 호출의 읽기 제한 시간은 2000밀리초로 둡니다.
- 제한 시간을 넘기면 저장해 둔 마지막 배송 상태를 대신 보여 줍니다.
- 제한 시간을 바꿀 때는 합의본을 먼저 고치고 배포합니다.',
    '자료를 검토해 주문 조회가 멈춘 것처럼 보이는 원인을 정리하고, 설정을 어떻게 고칠지와 그 이유를 팀장에게 보고하는 글을 작성하세요.',
    '- 배포된 읽기 제한 시간이 운영 기준에 적힌 값보다 길어 느린 호출을 끝까지 기다립니다. (자료: "read-timeout-ms: 3000")
- 기준 시간은 넘겼지만 설정 값 안이라 성공으로 처리되어 고객은 3초 가까이 기다렸습니다. (자료: "14:02:37 WARN tracking.call orderNo=F-88240 costMs=2,840 result=ok")',
    '3000 != 2000
2,840 > 2000
2,910 > 2000
3,004 > 3000',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '주문 조회 응답 지연과 타임아웃 설정 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '주문 서버 설정 파일에 배포된 읽기 제한 시간 값을 찾았는가', '3000', NULL, 25),
    ('JUDGE', '조회가 멈춘 것처럼 보이는 원인을 자료 근거로 설명했는가', NULL, '["설정 파일의 읽기 제한 시간과 운영 기준의 값을 나란히 인용한다", "기준 시간을 넘겼는데 성공으로 끝난 호출을 로그에서 든다"]', 30),
    ('JUDGE', '설정을 어떻게 고칠지 정하고 이유를 적었는가', NULL, '["읽기 제한 시간을 기준 값으로 맞추자고 제안한다", "제한 시간을 넘겼을 때 마지막 배송 상태를 보여 주는 동작을 함께 확인한다"]', 25),
    ('JUDGE', '고친 뒤 확인할 방법을 적었는가', NULL, '["배포 뒤 호출 시간 로그를 다시 본다", "문의 건수가 줄었는지 볼 기간을 정한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '가맹점 정산 배치 처리 건수 점검 보고',
    '■ 상황
가맹점 2,100곳의 카드 매출을 대신 정산해 주는 직원 35명 규모의 결제 대행 회사입니다. 매일 새벽 정산 배치가 전날 승인 건을 가맹점별로 묶어 입금 요청을 만듭니다. 오늘 아침 가맹점 세 곳에서 입금액이 예상보다 적다는 문의가 들어와 백엔드 팀이 아래 자료를 모았습니다.

■ 자료 1. 정산 배치 실행 로그
[settle-batch 2026-05-12 실행 로그]

02:00:03 INFO job.start date=2026-05-11 target=approved
02:04:41 INFO chunk.done no=1 read=1,250 written=1,250
02:09:18 INFO chunk.done no=2 read=1,250 written=1,250
02:13:52 WARN chunk.done no=3 read=1,360 written=1,180 skipped=180 reason=merchant_locked
02:13:55 INFO job.end status=COMPLETED

■ 자료 2. 운영팀 정산 결과 메일
보낸 사람: 운영팀 한지수
받는 사람: 백엔드 팀
제목: 5월 11일분 정산 결과 공유

안녕하세요. 5월 11일 승인 건 정산 결과를 공유합니다.
- 정산 대상: 3,860건
- 정산 완료: 3,860건
- 입금 요청 금액: 412,600,000원
배치가 정상 완료로 끝나 전 건 처리된 것으로 보고 있습니다.

■ 자료 3. 정산 배치 운영 기준
[정산 배치 운영 기준, 2026-01 개정]

1. 배치는 승인 건을 묶음 단위로 읽어 가맹점별 입금 요청을 만듭니다.
2. 가맹점 정보가 수정 중이면 해당 가맹점 건은 건너뛰고 다음 날 다시 처리합니다.
3. 건너뛴 건이 있으면 담당자가 당일 오전 중 수동으로 재처리합니다.
4. 건너뛴 건이 있어도 배치 상태는 완료로 기록됩니다.',
    '자료를 검토해 입금액이 적게 나온 원인을 근거와 함께 정리하고, 오늘 오전 안에 할 조치를 순서대로 적은 보고서를 작성하세요.',
    '- 세 번째 묶음에서 180건이 건너뛰어져 실제로 정산된 건수가 읽은 건수보다 적습니다. (자료: "02:13:52 WARN chunk.done no=3 read=1,360 written=1,180 skipped=180 reason=merchant_locked")
- 메일은 전 건이 정산됐다고 적었지만 로그의 기록 건수 합계와 다릅니다. (자료: "- 정산 완료: 3,860건")',
    '1,250 + 1,250 + 1,360 = 3,860
1,250 + 1,250 + 1,180 = 3,680
3,680 != 3,860
1,360 - 1,180 = 180',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '가맹점 정산 배치 처리 건수 점검 보고')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배치 로그에서 건너뛴 건이 나온 묶음의 기록 건수를 찾았는가', '1,180', NULL, 25),
    ('JUDGE', '입금액이 적게 나온 원인을 자료 근거로 설명했는가', NULL, '["로그의 묶음별 기록 건수를 더해 실제 정산 건수를 구한다", "메일의 정산 완료 건수와 로그 합계가 다름을 짚는다", "가맹점 정보 수정 중이라 건너뛰었다는 사유를 인용한다"]', 30),
    ('JUDGE', '오늘 오전에 할 조치를 순서대로 적었는가', NULL, '["건너뛴 건의 수동 재처리를 먼저 둔다", "문의한 가맹점에 안내할 내용을 적는다"]', 25),
    ('JUDGE', '같은 일이 반복되지 않게 할 방법을 제안했는가', NULL, '["건너뛴 건이 있을 때 배치 상태나 알림으로 드러나게 하는 방법을 적는다", "운영팀이 결과를 확인할 때 볼 숫자를 정한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '저녁 시간대 주문 생성 API 오류 급증 원인 분석',
    '■ 상황
직원 32명이 일하는 커머스 백엔드 팀입니다. 어제 저녁 시간대부터 주문 생성 API에서 서버 오류가 속출해 고객 문의가 들어왔습니다. 담당 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 게이트웨이 오류 로그
[2026-05-18 18:37:12] WARN gateway.retry path=/api/v1/orders upstream=order-svc-02 attempt=2 status=503 costMs=1523
[2026-05-18 18:37:13] WARN gateway.retry path=/api/v1/orders upstream=order-svc-02 attempt=3 status=503 costMs=1489
[2026-05-18 18:37:44] WARN gateway.retry path=/api/v1/orders upstream=order-svc-03 attempt=2 status=503 costMs=1607
[2026-05-18 19:02:31] WARN gateway.retry path=/api/v1/orders upstream=order-svc-02 attempt=3 status=503 costMs=1442
[2026-05-18 19:02:33] WARN gateway.retry path=/api/v1/orders upstream=order-svc-04 attempt=2 status=503 costMs=1710
[2026-05-18 19:41:07] WARN gateway.retry path=/api/v1/orders upstream=order-svc-03 attempt=3 status=503 costMs=1596
[202

■ 자료 2. 주문 서비스 재시도 설정
# order-service/application.yml (5월 18일 배포본)
spring:
  config:
    activate:
      on-profile: prod

order:
  retry:
    max-attempts: 3
    backoff-millis: 200
    retry-on-status:
      - 503
      - 429

cache:
  product-ttl-seconds: 300

■ 자료 3. 운영팀 메일
보낸 사람: 운영팀 정하늘
받는 사람: 백엔드팀
제목: 5월 18일 저녁 주문 생성 API 오류 집계

안녕하세요, 운영팀입니다.
어제 18시~20시 사이 주문 생성 API 실패 건수는 아래 표와 같습니다.

시간대 | 실패 건수
18시 | 2,914건
19시 | 1,302건
합계 | 4,300건

재시도는 실패 시 500ms 간격으로 3회 시도하도록 설정되어 있습니다.
배포 이후 인스턴스가 2대에서 3대로 늘었지만 오류가 줄지 않았습니다.

■ 자료 4. 배포 이력
[5월 18일 배포 이]
- 17:50 order-service v2.13.0 배포 (인스턴스 2대 -> 3대)
- 상품 캐시 TTL 3600초 -> 300초 변경
- 주문 생성 API 재시도 정책: 최대 3회, 간격 200ms
- 18:37 첫 503 발생',
    '자료를 검토해 주문 생성 API 오류가 늘어난 원인을 정리하고, 오늘 할 조치와 재발 방지 계획을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 설정 파일의 재시도 간격이 메일에 적힌 500ms와 달라 실제 동작과 문서가 다릅니다. (자료: "backoff-millis: 200")
- 시간대별 실패 건수를 더한 값과 메일 본문 합계가 달라 집계 기준을 다시 확인해야 합니다. (자료: "합계 | 4,300건")',
    '2,914 + 1,302 = 4,216
4,216 != 4,300
3 * 200 = 600',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '저녁 시간대 주문 생성 API 오류 급증 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '재시도 설정 파일에서 백엔드가 사용하는 재시도 간격을 나타내는 값을 찾았는가', '200', NULL, 20),
    ('FIND', '운영팀 메일의 시간대별 실패 건수 표에서 19시 실패 건수를 찾았는가', '1,302', NULL, 20),
    ('JUDGE', '오류가 늘어난 원인을 자료 근거로 설명했는가', NULL, '["설정 파일의 재시도 간격과 메일에 적힌 간격이 다름을 지적한다", "배포 이력의 캐시 TTL 변경과 오류 발생 시점의 관계를 확인한다", "메일의 시간대별 실패 건수와 합계 표를 함께 인용한다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["재시도 간격과 시도 횟수 설정을 먼저 조정할 일로 제시한다", "이미 발생한 실패 건수를 어떻게 처리할지 적는다"]', 20),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["설정 값을 바꾼 뒤 실패 건수를 다시 확인할 시점을 적는다", "인스턴스 증설과 재시도 정책 중 어느 것이 우선인지 근거를 든다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '삭제한 상품이 검색에 남는 색인 갱신 배치 실패',
    '■ 상황
직원 32명이 일하는 상품 12만 개 규모 커머스 회사입니다. 판매자가 상품을 삭제하거나 숨김 처리하면 검색 색인에서 지워야 하는데, 4월 12일 이후 삭제한 상품이 검색에 계속 노출된다는 고객 문의가 이틀 동안 41건 들어왔습니다. 백엔드 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 색인 갱신 배치 로그
[search-indexer 배치 실행 로그, 2026-04-13]

2026-04-13 03:12:47.583+09 [INFO] indexer-start target=product-v1 mode=full
2026-04-13 03:12:47.592+09 [INFO] load-queue deleted=1032 failed=57
2026-04-13 03:15:02.114+09 [WARN] option-missing skip productId=338-22-815 type=SKIP
2026-04-13 03:15:02.119+09 [WARN] option-missing skip productId=338-22-816 type=SKIP
2026-04-13 03:39:26.401+09 [INFO] indexer-finish processed=1032 failed=57 duration=1638.824
2026-04-13 09:00:00.000+09 [ERROR] scheduler-task timeout task=search-indexer elapsed=32400ms

■ 자료 2. 색인 상태 조회 API 응답
[GET /v1/search/index/status, 2026-04-13 15:20:31]

{
  "totalProducts": 69140,
  "indexedAt": "2026-04-13T03:39:26+09",
  "pendingDelete": 57,
  "lastDeletedCount": 1032
}

■ 자료 3. 운영팀 메일
보낸 사람: 운영팀 김유리
받는 사람: 검색팀
제목: 4월 12일 상품 삭제 요청 처리 결과 확인 요청

안녕하세요, 운영팀입니다.
4월 12일 오후 3시에서 다음 날 오전 1시 사이 판매자 삭제 요청이 1,284건 들어왔습니다.
배치가 몇 건을 처리했는지 확인해 주세요.',
    '자료를 검토해 삭제한 상품이 검색에 남는 원인을 정리하고, 오늘 할 조치와 재발 방지 계획을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 배치가 처리한 1,032건과 실패 57건을 더하면 1,089건으로, 운영팀이 받은 요청 1,284건보다 195건 적습니다. (자료: "load-queue deleted=1032 failed=57")
- 색인에서 지워지지 않고 남은 상품이 57건이라는 뜻으로, 삭제 요청이 색인에서 완전히 지워지지 않았음을 보여줍니다. (자료: ""pendingDelete": 57")',
    '1,032 + 57 = 1,089
1,284 - 1,032 = 252
1,284 != 1,032 + 57',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '삭제한 상품이 검색에 남는 색인 갱신 배치 실패')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배치에서 처리하지 못한 상품 수를 자료에서 찾았는가', '57', NULL, 25),
    ('JUDGE', '삭제한 상품이 검색에 남는 원인을 자료 근거로 설명했는가', NULL, '["배치 처리 1,032건과 실패 57건을 함께 인용한다", "운영팀이 받은 요청 건수와 배치 처리 건수가 다름을 지적한다"]', 30),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["남은 57건을 먼저 처리하는 일을 제시한다", "삭제 요청이 배치에 들어오지 않은 195건을 확인하는 방법을 적는다"]', 25),
    ('JUDGE', '재발 방지 계획을 제시했는가', NULL, '["삭제 요청 건수와 색인 반영 건수를 자동으로 비교하는 방법을 적는다", "배치 실패나 시간 초과를 알려주는 기준을 정한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '번들 상품 주문에서 할인 중복 적용으로 매출액 불일치',
    '■ 상황
직원 48명이 일하는 생활용품 공동구매 커머스 회사입니다. 세트 구성을 묶어 파는 번들 상품이 이번 달 매출의 3할 이상을 차지합니다. 지난주부터 번들 주문에서 할인이 두 번 적용된 건이 있다는 제보가 들어와 매출팀이 장부와의 차이를 문의해 왔습니다. 개발팀은 주문 생성 API의 할인 계산 로직을 조사하고 아래 자료를 모았습니다.

■ 자료 1. 주문 생성 로그
[order-service / order.create]
2026-04-13 20:15:07 INFO order.create orderNo=O-20260413-0182 unitPrice=32000 qty=2 bundleCode=B-SET-03 bundleRate=12 couponAmount=5000 finalAmount=61560
2026-04-13 20:17:31 INFO order.create orderNo=O-20260413-0187 unitPrice=18000 qty=3 bundleCode=B-SET-05 bundleRate=15 couponAmount=2000 finalAmount=47800
2026-04-13 20:21:44 INFO order.create orderNo=O-20260413-0194 unitPrice=25500 qty=1 bundleCode=B-SET-03 bundleRate=12 couponAmount=5000 finalAmount=27440
2026-04-13 21:03:56 INFO order.create orderNo=O-20260413-0231 unitPrice=41000 qty=2 bundleCode=B-SET-07 bundleRate=18 couponAmount=3000 finalAmount=69240
2026-04-13 21:38:19 INFO order.create orderNo=O-20260

■ 자료 2. 번들 할인 정책 문서
[가격 정책 v3.2, 2026-04-01 개정]

제1조 (번들 할인)
번들 구성 상품 합계에 번들 할인율을 적용한다.

제2조 (쿠폰 병행)
번들 할인이 적용된 주문에는 정액 쿠폰을 중복 사용할 수 없다.

제3조 (정원)
번들 할인율은 0에서 20까지 정수만 사용할 수 있다.

제4조 (노출 문구)
상품 상세 페이지에는 번들 할인율을 표시한다.

■ 자료 3. 할인 계산 코드
// bundle-discount-service
public int applyBundle(int unitPrice, int qty, String code) {
    int total = unitPrice * qty;
    int rate = policyRate(code); // 정수 %
    return total - (total * rate / 100);
}

public int applyCoupon(int amount, String code) {
    Coupon c = couponRepo.get(code);
    if (!c.isEnabled()) return amount;
    return amount - c.getValue();
}

public int checkout(int unitPrice, int qty, String code) {
    int total = applyBundle(unitPrice, qty, code);
    return total - couponService.value(code);
}',
    '자료를 검토해 번들 주문에서 할인이 중복 적용된 원인을 자료 근거로 설명하고, 오늘 적용할 조치와 재발 방지 계획을 우선순위를 두어 A4 1쪽 보고서로 제출하세요.',
    '- 번들 할인 12%와 정액 쿠폰 5,000원이 같은 주문에서 함께 적용되어 중복 할인이 발생했다. (자료: "bundleRate=12 couponAmount=5000 finalAmount=61560")
- 정책은 두 할인의 병행을 금지하는데 코드와 로그는 둘을 함께 차감하고 있다. (자료: "번들 할인이 적용된 주문에는 정액 쿠폰을 중복 사용할 수 없다.")',
    '32000 * 2 = 64000
64000 - (64000 * 12 / 100) = 56320
56320 - 5000 != 61560',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '번들 상품 주문에서 할인 중복 적용으로 매출액 불일치')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '로그에서 번들 할인율과 쿠폰 금액이 함께 적용된 주문을 찾았는가', '61560', NULL, 20),
    ('FIND', '정책 문서에서 정한 번들 할인율 범위를 확인했는가', '20', NULL, 20),
    ('JUDGE', '할인이 중복 적용된 원인을 자료 근거로 설명했는가', NULL, '["코드에서 번들 할인과 쿠폰을 순서대로 함께 차감하는 구조를 지적한다", "정책 문서의 중복 사용 금지 조항과 코드 동작이 다름을 대조한다", "로그의 finalAmount를 정상 계산액과 비교해 차이를 보여 준다"]', 25),
    ('JUDGE', '오늘 적용할 조치와 우선순위를 정했는가', NULL, '["중복 차단을 먼저 적용할 대상으로 제시한다", "이미 잘못된 금액으로 결제된 주문을 어떻게 처리할지 적는다"]', 20),
    ('JUDGE', '재발 방지 확인 방법을 제시했는가', NULL, '["할인 계산 결과를 다시 검증하는 시점을 적는다", "번들 할인율 범위를 정수로 제한하는 방법을 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '결제 승인 알림 실패로 남은 주문 상태 정리는 어떻게 할까',
    '■ 상황
직원 32명이 일하는 커머스 회사로, 주문과 결제를 담당하는 백엔드 팀이 있습니다. 결제대행사에서 승인 결과를 알려주는 알림을 order-service가 받아 주문 상태를 바꾸는데, 최근 사흘 동안 결제는 됐는데 주문은 대기 상태로 남는 고객 문의가 43건 들어왔습니다. 팀은 어떤 시간대에 실패가 몰렸는지, 재시도가 몇 번까지 가능한지 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 알림 수신 로그
[order-service 알림 수신 로그, 2026-04-13]

09:12:44 WARN webhook.receive order=ORD-3371 provider=payco result=fail status=503
09:12:45 WARN webhook.retry order=ORD-3371 attempt=2 result=fail status=503
09:14:02 INFO webhook.receive order=ORD-3372 provider=payco result=ok status=200
14:03:19 WARN webhook.receive order=ORD-3388 provider=payco result=fail status=503
14:03:20 WARN webhook.retry order=ORD-3388 attempt=1 result=fail status=503
14:03:21 WARN webhook.retry order=ORD-3388 attempt=2 result=fail status=503
14:03:22 WARN webhook.retry order=ORD-3388 attempt=3 result=fail status=503
14:03:23 ERROR webhook.discard order=ORD-3388 reason=max-attempts-reached
14:05:47 INFO webhook.receive order=3

■ 자료 2. 알림 수신 설정 파일
# order-service/application.yml (2026-04-13 배포본)
webhook:
  provider: payco
  receive-path: /hooks/payco
  retry-interval-seconds: 60
  max-attempts: 3
  discard-after-fail: true

■ 자료 3. 결제대행사 정산 요약 메일
보낸 사람: 결제대행사 정산팀
받는 사람: order-service 운영팀
제목: 4월 13일 알림 발송 결과 안내

안녕하세요, 정산팀입니다.
4월 13일 주문 알림은 총 4,820건을 발송했습니다.
그중 실패로 기록된 건은 128건입니다.
실패한 건은 3분 간격으로 5회까지 재시도했고, 그 뒤에도 실패하면 버립니다.
재시도로 성공한 건은 96건입니다.

■ 자료 4. 사내 시간대별 집계 표
[4월 13일 알림 수신 집계, 운영팀 작성]

시간대 | 수신 | 실패
09시대 | 640 | 52
10시대 | 705 | 31
14시대 | 812 | 44
15시대 | 690 | 10
합계 | 2,847 | 137',
    '자료를 검토해 주문 상태가 대기에서 바뀌지 않은 원인을 정리하고, 오늘 할 조치와 재발 방지 방법을 우선순위를 정해 A4 1쪽 보고서로 제출하세요.',
    '- 메일에 적힌 재시도 기준과 서비스 설정 파일의 값이 달라, 실제 재시도가 몇 번까지 갔는지 메일만 보고 판단하면 잘못된 결론에 이릅니다. (자료: "실패한 건은 3분 간격으로 5회까지 재시도했고, 그 뒤에도 실패하면 버립니다.")
- 사내 집계 표의 실패 합계는 137건인데 결제대행사가 보낸 실패 건수는 128건으로, 두 집계가 달라 어느 쪽을 기준으로 볼지 정해야 합니다. (자료: "합계 | 2,847 | 137")',
    '52 + 31 + 44 + 10 = 137
640 + 705 + 812 + 690 = 2,847
137 != 128
60 * 5 = 300',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '결제 승인 알림 실패로 남은 주문 상태 정리는 어떻게 할까')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '사내 시간대별 집계 표에서 실패가 가장 많았던 09시간대의 실패 건수를 찾았는가', '52', NULL, 20),
    ('FIND', '결제대행사 메일에 적힌 실패 건수를 확인했는가', '128', NULL, 15),
    ('JUDGE', '주문 상태가 대기에서 바뀌지 않은 원인을 자료 근거로 설명했는가', NULL, '["재시도 횟수와 간격을 설정 파일 값과 메일 값으로 나눠 적는다", "실패한 주문에 대해 재시도가 끝난 뒤 처리가 버려졌다는 점을 로그에서 인용한다", "실패가 몰린 시간대를 표와 메일 숫자로 함께 제시한다"]', 20),
    ('JUDGE', '두 집계의 실패 건수가 다른 사실을 확인하고 어느 쪽을 기준으로 볼지 정했는가', NULL, '["사내 표 합계 137건과 메일의 128건을 비교해 다름을 지적한다", "시간대 표에 없는 시간대의 실패가 섞여 있을 수 있음을 언급한다"]', 15),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["실패한 주문을 다시 어떻게 처리할지 먼저 제시한다", "재시도 기준을 한 곳으로 맞추는 방법을 적는다"]', 15),
    ('JUDGE', '재발을 막을 확인 계획을 적었는가', NULL, '["실패 건수를 시간대별로 다시 집계해 확인할 시점을 적는다", "결제대행사와 재시도 기준을 문서로 확인하는 방법을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 백엔드 / 중급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '주문 조회 기능의 응답 지연과 색인 점검',
    '■ 상황
주문 1,200만 건이 쌓인 직원 55명 규모의 꽃 배달 서비스 회사입니다. 고객이 지난 주문을 조회하는 화면이 점점 느려져 5초 넘게 걸린다는 문의가 이번 달에 38건 들어왔습니다. 백엔드 팀이 조회 쿼리와 색인을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 주문 조회 쿼리
-- order/OrderQuery.sql
SELECT order_id, status, total_amount, ordered_at
FROM orders
WHERE customer_id = :customerId
  AND ordered_at >= :from
ORDER BY ordered_at DESC
LIMIT 20;

■ 자료 2. 주문 표 색인 목록
[orders 표 색인 목록, 2026-06-10]

색인 이름 | 대상 열
orders_pkey | order_id
idx_orders_status | status
idx_orders_ordered_at | ordered_at

■ 자료 3. 쿼리 실행 계획 요약
[주문 조회 쿼리 실행 계획 요약]

사용한 색인: idx_orders_ordered_at
읽은 행 수: 3,650,000
돌려준 행 수: 20
걸린 시간(밀리초): 5,400

■ 자료 4. 성능 기준 문서
[조회 기능 성능 기준]

- 고객 화면의 조회는 300밀리초 안에 응답합니다.
- 조회 조건에 쓰는 열에는 색인을 둡니다.
- 읽은 행 수가 돌려준 행 수의 1,000배를 넘으면 색인을 점검합니다.',
    '자료를 검토해 주문 조회가 느린 원인을 실행 계획의 숫자로 설명하고, 색인을 어떻게 고칠지와 확인 방법을 보고서로 작성하세요.',
    '- 조회 조건에 고객 번호를 쓰는데 주문 표에는 고객 번호 색인이 없습니다. (자료: "WHERE customer_id = :customerId")
- 20행을 돌려주려고 수백만 행을 읽고 있습니다. (자료: "읽은 행 수: 3,650,000")',
    '20 * 1,000 = 20,000
3,650,000 > 20,000
5,400 > 300',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '주문 조회 기능의 응답 지연과 색인 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '실행 계획에서 쿼리가 읽은 행 수를 찾았는가', '3,650,000', NULL, 15),
    ('FIND', '실행 계획에서 쿼리에 걸린 시간을 찾았는가', '5,400', NULL, 15),
    ('JUDGE', '조회가 느린 원인을 실행 계획의 숫자로 설명했는가', NULL, '["읽은 행 수와 돌려준 행 수를 견줘 기준을 넘는다는 점을 보인다", "조회 조건의 열에 색인이 없다는 점을 색인 목록으로 보인다", "걸린 시간이 성능 기준을 넘는다는 점을 적는다"]', 35),
    ('JUDGE', '색인을 어떻게 고칠지 제안했는가', NULL, '["고객 번호와 주문 시각을 함께 다루는 색인을 제안한다", "큰 표에 색인을 만들 때 서비스에 주는 영향을 줄이는 방법을 적는다"]', 20),
    ('JUDGE', '확인 방법을 적었는가', NULL, '["고친 뒤 실행 계획의 읽은 행 수와 걸린 시간을 다시 잰다", "성능 기준 안인지 확인한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '쿠폰 사용 한도 초과 발급 원인 분석',
    '■ 상황
회원 60만 명인 직원 49명 규모의 도시락 배달 앱 회사입니다. 선착순 5,000명에게만 주기로 한 할인 쿠폰이 한도를 넘겨 쓰였다는 정산팀 연락을 받았습니다. 백엔드 팀이 쿠폰 사용 처리 코드를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 쿠폰 사용 처리 코드
// coupon/RedeemService.java
public void redeem(long couponId, long userId) {
    Coupon c = couponRepository.findById(couponId);
    if (c.getUsedCount() >= c.getLimit()) {
        throw new SoldOutException();
    }
    c.setUsedCount(c.getUsedCount() + 1);
    couponRepository.save(c);
    usageRepository.insert(couponId, userId);
}

■ 자료 2. 쿠폰 사용 집계
[쿠폰 LUNCH-JUNE 사용 집계, 2026-06-08]

항목 | 값
쿠폰 한도 | 5,000
쿠폰 표의 사용 횟수 | 5,000
사용 내역 표의 행 수 | 5,730
쿠폰 한 장 할인 금액(원) | 3,000

■ 자료 3. 행사 당일 요청 기록
[행사 시작 직후 1분 요청 기록]

12:00:00 ~ 12:00:59 쿠폰 사용 요청 9,400건
같은 시각 서버 대수 8대
동시에 처리 중이던 요청 최대 620건

■ 자료 4. 쿠폰 기능 설계 문서
[쿠폰 사용 설계]

- 사용 횟수 확인과 증가는 한 번의 처리로 묶어 동시에 들어온 요청이 겹치지 않게 합니다.
- 사용 내역 표의 행 수는 쿠폰 표의 사용 횟수와 같아야 합니다.',
    '자료를 검토해 쿠폰이 한도를 넘겨 쓰인 원인을 코드와 집계로 설명하고, 초과분의 금액과 코드를 어떻게 고칠지 보고서로 작성하세요.',
    '- 사용 횟수를 읽어 확인한 뒤 따로 저장해, 동시에 들어온 요청들이 같은 값을 읽고 모두 통과합니다. (자료: "if (c.getUsedCount() >= c.getLimit()) {")
- 실제로 쓰인 쿠폰 수가 한도보다 730장 많고 쿠폰 표의 사용 횟수와도 다릅니다. (자료: "사용 내역 표의 행 수 | 5,730")',
    '5,730 - 5,000 = 730
730 * 3,000 = 2,190,000
5,730 != 5,000',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '쿠폰 사용 한도 초과 발급 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '사용 집계에서 사용 내역 표의 행 수를 찾았는가', '5,730', NULL, 25),
    ('JUDGE', '한도를 넘겨 쓰인 원인을 코드로 설명했는가', NULL, '["확인과 증가가 따로 이루어지는 코드의 순서를 든다", "동시에 들어온 요청이 같은 사용 횟수를 읽는 상황을 설명한다", "설계 문서의 요구와 견준다"]', 35),
    ('JUDGE', '초과분의 규모와 금액을 계산했는가', NULL, '["사용 내역의 행 수에서 한도를 빼 초과 장수를 구한다", "한 장 할인 금액을 곱해 초과 금액을 구한다"]', 20),
    ('JUDGE', '코드를 어떻게 고칠지 제안했는가', NULL, '["확인과 증가를 한 번의 처리로 묶는 방법을 적는다", "동시에 요청을 보내 한도가 지켜지는지 확인한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '자동 로그아웃이 되지 않는 문제와 세션 설정 검토',
    '■ 상황
병원 600곳이 쓰는 직원 51명 규모의 진료 예약 관리 프로그램 회사입니다. 공용 컴퓨터에서 자리를 비워도 로그아웃이 되지 않는다는 병원 문의가 이번 달에 9건 들어왔습니다. 백엔드 팀이 세션 만료 설정을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 관리 프로그램 세션 설정
# clinic-admin/session.yml (2026-03-02 배포)
session:
  idle-timeout-minutes: 1800
  absolute-timeout-hours: 72
  remember-me: false

■ 자료 2. 보안 운영 기준
[병원용 프로그램 보안 운영 기준]

- 30분 동안 사용이 없으면 자동으로 로그아웃합니다.
- 로그인한 지 12시간이 지나면 사용 중이어도 다시 로그인하게 합니다.
- 기준 값은 계약서의 보안 조항과 같습니다.

■ 자료 3. 3월 배포 변경 메모
[2026-03-02 변경 메모]

- 세션 저장 방식을 바꾸면서 설정 항목의 단위가 초에서 분으로 바뀌었습니다.
- 기존 값을 그대로 옮겨 적었습니다.
- 자동 로그아웃 시험은 하지 않았습니다.

■ 자료 4. 병원 문의 요약
[자동 로그아웃 관련 문의 요약]

- 점심시간 뒤에도 오전에 로그인한 화면이 그대로 열려 있음
- 다음 날 아침에도 전날 로그인 상태가 유지됨
- 접수대 공용 컴퓨터에서 환자 정보가 보였다는 지적이 있었음',
    '자료를 검토해 자동 로그아웃이 되지 않는 원인을 설명하고, 설정을 어떻게 고칠지와 병원에 안내할 내용을 보고서로 작성하세요.',
    '- 단위가 분으로 바뀌었는데 초 단위 값을 그대로 옮겨 사용이 없어도 30시간 동안 로그아웃되지 않습니다. (자료: "idle-timeout-minutes: 1800")
- 단위가 바뀐 설정에 예전 값을 그대로 적은 것이 원인입니다. (자료: "- 기존 값을 그대로 옮겨 적었습니다.")',
    '1800 / 60 = 30
1800 != 30
72 > 12',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '자동 로그아웃이 되지 않는 문제와 세션 설정 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '세션 설정에 배포된 미사용 만료 시간 값을 찾았는가', '1800', NULL, 25),
    ('JUDGE', '자동 로그아웃이 되지 않는 원인을 설명했는가', NULL, '["설정 값과 운영 기준의 값을 나란히 인용한다", "설정 값을 시간으로 바꿔 얼마나 긴지 계산한다", "단위가 바뀌었다는 변경 메모를 원인으로 든다"]', 35),
    ('JUDGE', '다른 설정 값도 기준과 견주었는가', NULL, '["로그인 유지 최대 시간도 기준보다 길다는 점을 짚는다", "두 값을 모두 기준에 맞추자고 제안한다"]', 25),
    ('JUDGE', '병원에 안내할 내용을 정했는가', NULL, '["환자 정보가 보였을 수 있다는 점을 알린다", "고치기 전까지 자리를 비울 때 직접 로그아웃하도록 안내한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '사진 올리기 실패 문의와 용량 제한 설정 대조',
    '■ 상황
회원 30만 명인 직원 44명 규모의 반려동물 사진 공유 앱 회사입니다. 안내문에는 사진을 50메가바이트까지 올릴 수 있다고 적혀 있는데, 큰 사진을 올리면 실패한다는 문의가 이번 주에 34건 들어왔습니다. 백엔드 팀이 용량 제한 설정을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 앱 서버 올리기 설정
# photo-api/application.yml
upload:
  max-file-size-mb: 50
  allowed-types: [jpg, png, heic]
  storage: object-storage

■ 자료 2. 앞단 프록시 설정 발췌
# proxy/photo.conf (2026-04-30 교체)
upstream photo_api { server photo-api:8080; }
location /api/photos {
  proxy_pass http://photo_api;
  # 요청 본문 최대 크기(MB)
  body_limit_mb 10;
}

■ 자료 3. 사진 올리기 실패 로그
[proxy 접근 로그 요약, 2026-05-11 ~ 2026-05-15]

13:02:41 POST /api/photos sizeMb=23 status=413
13:05:19 POST /api/photos sizeMb=8 status=201
13:09:57 POST /api/photos sizeMb=41 status=413
주간 요약: status=413 건수 137, 앱 서버 도달 건수 0

■ 자료 4. 프록시 교체 작업 메모
[2026-04-30 프록시 교체 작업 메모]

- 새 프록시로 교체하면서 설정을 처음부터 다시 작성했습니다.
- 본문 크기 제한은 기본 예시 값을 그대로 두었습니다.
- 올리기 시험은 작은 사진 한 장으로만 했습니다.',
    '자료를 검토해 큰 사진 올리기가 실패하는 원인을 정리하고, 설정을 어떻게 고칠지와 교체 작업 절차에서 보완할 점을 보고서로 작성하세요.',
    '- 프록시의 본문 크기 제한이 앱 서버의 제한보다 작아 큰 사진이 앱 서버에 닿기 전에 거절됩니다. (자료: "body_limit_mb 10;")
- 거절된 요청이 앱 서버에 한 건도 닿지 않아 앱 서버 로그에는 실패가 남지 않았습니다. (자료: "주간 요약: status=413 건수 137, 앱 서버 도달 건수 0")',
    '10 < 50
23 > 10
41 > 10
41 < 50',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '사진 올리기 실패 문의와 용량 제한 설정 대조')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '실패 로그의 주간 요약에서 거절된 요청 건수를 찾았는가', '137', NULL, 25),
    ('JUDGE', '올리기가 실패하는 원인을 자료 근거로 설명했는가', NULL, '["앱 서버의 제한과 프록시의 제한을 나란히 인용한다", "실패한 요청의 크기가 두 제한 사이에 있다는 점을 로그로 보인다", "거절이 프록시에서 일어난다는 점을 설명한다"]', 30),
    ('JUDGE', '설정을 어떻게 고칠지 정했는가', NULL, '["프록시의 제한을 앱 서버와 안내문의 값에 맞춘다", "고친 뒤 큰 사진으로 올리기를 확인한다"]', 25),
    ('JUDGE', '교체 작업 절차에서 보완할 점을 짚었는가', NULL, '["기본 예시 값을 그대로 둔 점을 든다", "작은 사진으로만 시험한 점을 들고 한도 근처 크기로 시험하자고 제안한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '가격 변경 뒤 예전 가격이 보이는 문제 조사',
    '■ 상황
상품 6만 개를 파는 직원 55명 규모의 반려동물 용품 쇼핑몰 회사입니다. 판매자가 가격을 바꿨는데도 상품 화면에 예전 가격이 한동안 보인다는 판매자 문의가 이번 주에 23건 들어왔습니다. 백엔드 팀은 가격 임시 저장 구간을 의심하고 아래 자료를 모았습니다.

■ 자료 1. 상품 서버 임시 저장 설정
# product-api/cache.yml (2026-03-20 배포)
price-cache:
  store: redis
  ttl-seconds: 600
  refresh-on-update: false
stock-cache:
  store: redis
  ttl-seconds: 30
  refresh-on-update: true

■ 자료 2. 판매자 문의 처리 기록
[가격 반영 지연 문의, 고객지원팀 정리]

접수 번호 | 가격 변경 시각 | 예전 가격 확인 시각
Q-3301 | 10:02:10 | 10:08:45
Q-3307 | 11:15:00 | 11:23:30
Q-3312 | 13:40:22 | 13:49:05
Q-3318 | 15:05:41 | 15:09:02

■ 자료 3. 가격 표시 정책 문서
[가격 표시 정책, 2025-11 제정]

- 판매자가 바꾼 가격은 늦어도 300초 안에 상품 화면에 반영합니다.
- 반영이 늦어 예전 가격으로 결제된 주문은 차액을 회사가 부담합니다.
- 임시 저장 시간을 바꿀 때는 정책 담당자의 확인을 받습니다.

■ 자료 4. 3월 배포 회의록
일시: 2026-03-18 16:00
참석: 백엔드 4명

- 상품 조회 부하를 줄이려고 가격 임시 저장 시간을 늘리기로 했습니다.
- 가격이 바뀌면 임시 저장 값을 바로 지우는 기능은 다음 배포로 미뤘습니다.
- 정책 담당자 확인은 배포 뒤에 받기로 했습니다.',
    '자료를 검토해 예전 가격이 보이는 원인을 정리하고, 지금 바로 할 조치와 다음 배포에 넣을 내용을 구분해 보고서를 작성하세요.',
    '- 가격 임시 저장 시간이 정책의 반영 기한보다 두 배 길게 배포되었습니다. (자료: "ttl-seconds: 600")
- 가격이 바뀌어도 임시 저장 값을 지우지 않아 저장 시간이 끝날 때까지 예전 가격이 남습니다. (자료: "refresh-on-update: false")',
    '600 != 300
600 / 300 = 2
600 / 60 = 10',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '가격 변경 뒤 예전 가격이 보이는 문제 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배포된 설정에서 가격 임시 저장 시간 값을 찾았는가', '600', NULL, 20),
    ('JUDGE', '예전 가격이 보이는 원인을 자료 근거로 설명했는가', NULL, '["임시 저장 시간 설정과 정책의 반영 기한을 나란히 인용한다", "가격 변경 때 임시 저장 값을 지우지 않는 설정을 든다", "문의 기록에서 변경 뒤 5분을 넘겨 예전 가격이 보인 사례를 든다"]', 25),
    ('JUDGE', '지금 할 조치와 다음 배포 내용을 구분했는가', NULL, '["임시 저장 시간을 정책 기한 안으로 줄이는 일을 바로 할 조치로 둔다", "가격 변경 때 임시 저장 값을 지우는 기능을 다음 배포에 넣는다"]', 20),
    ('JUDGE', '정책 위반으로 생긴 영향을 다뤘는가', NULL, '["예전 가격으로 결제된 주문의 차액 처리를 언급한다", "정책 담당자 확인을 받지 않고 배포한 점을 적는다"]', 20),
    ('JUDGE', '조치 뒤 확인 방법을 적었는가', NULL, '["가격 변경 뒤 반영까지 걸린 시간을 다시 잰다", "문의 건수를 볼 기간을 정한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '포인트 중복 적립 규모 파악과 회수 계획',
    '■ 상황
회원 40만 명이 쓰는 직원 70명 규모의 도서 구독 서비스 회사입니다. 결제가 끝나면 주문 한 건마다 포인트 1,000점을 적립합니다. 지난 금요일 결제 서버 장애 뒤로 포인트가 두 번 들어왔다는 글이 고객 게시판에 올라와 백엔드 팀이 아래 자료를 모았습니다.

■ 자료 1. 포인트 적립 서버 로그
[point-service 2026-06-05 적립 로그 요약]

21:14:02 WARN payment.callback timeout orderNo=B-550812 retry=1
21:14:05 INFO point.earn orderNo=B-550812 amount=1000 txId=P-90021
21:14:09 INFO point.earn orderNo=B-550812 amount=1000 txId=P-90024
21:40:00 INFO summary window=21:00~22:00 callbacks=1,482 orders=1,396 duplicated=86

■ 자료 2. 일별 포인트 원장 집계
[포인트 원장 집계, 정산팀 추출]

날짜 | 적립 건수 | 적립 포인트
6월 3일(수) | 5,210 | 5,210,000
6월 4일(목) | 5,340 | 5,340,000
6월 5일(금) | 5,926 | 5,926,000

■ 자료 3. 장애 회고 회의록
일시: 2026-06-08 10:00
참석: 백엔드 3명, 정산팀 1명, 고객지원 1명

- 결제 서버가 21시대에 응답을 늦게 주어 결제 완료 알림이 다시 전송되었습니다.
- 중복 적립은 68건으로 파악했고 전부 회수하기로 했습니다.
- 적립 요청에 주문 번호 중복 검사가 없다는 점을 확인했습니다.
- 고객 공지는 회수 전에 먼저 올리기로 했습니다.

■ 자료 4. 포인트 적립 규칙
[포인트 적립 규칙]

- 결제 완료 주문 한 건에 1,000점을 한 번만 적립합니다.
- 잘못 적립된 포인트는 고객에게 알린 뒤 회수합니다.
- 이미 사용한 포인트는 회수하지 않고 회사 비용으로 처리합니다.',
    '자료를 검토해 중복 적립이 생긴 원인과 실제 규모를 정리하고, 회수 절차와 재발 방지 방법을 담은 보고서를 작성하세요.',
    '- 한 시간 동안 알림이 주문보다 86번 더 들어와 그만큼 중복 적립되었습니다. (자료: "21:40:00 INFO summary window=21:00~22:00 callbacks=1,482 orders=1,396 duplicated=86")
- 회의록의 건수가 로그 요약의 중복 건수보다 적어 회수 대상이 빠질 수 있습니다. (자료: "- 중복 적립은 68건으로 파악했고 전부 회수하기로 했습니다.")',
    '1,482 - 1,396 = 86
86 != 68
86 * 1,000 = 86,000',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '포인트 중복 적립 규모 파악과 회수 계획')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '적립 로그 요약에서 한 시간 동안 들어온 결제 완료 알림 수를 찾았는가', '1,482', NULL, 15),
    ('FIND', '회의록에 적힌 중복 적립 건수를 찾았는가', '68', NULL, 15),
    ('JUDGE', '중복 적립이 생긴 원인을 자료 근거로 설명했는가', NULL, '["같은 주문 번호로 적립이 두 번 기록된 로그를 인용한다", "결제 완료 알림이 다시 전송된 경위를 적는다", "주문 번호 중복 검사가 없다는 점을 원인으로 든다"]', 20),
    ('JUDGE', '실제 중복 규모를 다시 계산했는가', NULL, '["알림 수에서 주문 수를 빼 중복 건수를 구한다", "회의록의 건수와 로그 요약의 건수가 다름을 짚는다", "회수할 포인트 합계를 계산한다"]', 20),
    ('JUDGE', '회수 절차를 규칙에 맞게 정했는가', NULL, '["고객에게 먼저 알린 뒤 회수한다는 순서를 지킨다", "이미 사용한 포인트의 처리 방법을 적는다"]', 15),
    ('JUDGE', '재발 방지 방법을 제안했는가', NULL, '["주문 번호로 중복 적립을 막는 방법을 적는다", "배포 뒤 확인할 지표를 정한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '재고 예약 실패와 재시도 폭주 분석',
    '■ 상황
직원 32명이 일하는 커머스 백엔드 팀입니다. 최근 이틀 동안 재고 예약 API에서 500 오류가 급증해 주문 실패 문의가 늘었습니다. 개발팀이 원인을 찾기 위해 아래 자료를 모았습니다.

■ 자료 1. 재고 예약 API 오류 로그
[api-gateway access log]
2026-04-13 09:12:44 WARN reserve-service timeout target=stock-db pool=active:48/50 waitMs=3000 result=timeout
2026-04-13 09:12:51 ERROR reserve-api status=500 code=DB_TIMEOUT path=/api/v1/reservations costMs=3021
2026-04-13 09:13:07 WARN reserve-service timeout target=stock-db pool=active:50/50 waitMs=3000 result=timeout
2026-04-13 09:13:22 ERROR reserve-api status=500 code=DB_TIMEOUT path=/api/v1/reservations costMs=3044
2026-04-13 09:14:03 INFO reserve-api status=200 path=/api/v1/reservations costMs=412

■ 자료 2. 재고 서비스 설정 파일
# stock-service/application.yml (4월 배포본)
stock:
  db:
    pool-size: 50
    connection-timeout-ms: 3000
  reserve:
    retry-max: 5
    retry-backoff-ms: 200
  cache:
    ttl-seconds: 60

■ 자료 3. 배치 실행 로그
[stock-sync-batch 4월 13일]
02:00:03 INFO batch.start mode=full target=sku_count
02:00:04 INFO batch.read skuCount=184,320
02:07:51 WARN batch.slowQuery table=stock_sku rows=184320 costMs=471000
02:11:20 INFO batch.write updated=184320 failed=0
02:11:22 INFO batch.end totalMs=679000

■ 자료 4. 모니터링 대시보드 요약
[4월 13일 재고 예약 API 지표, 분 단위 집계]
09시: 요청 4,215건, 실패 388건
10시: 요청 4,690건, 실패 512건
11시: 요청 3,977건, 실패 447건
합계: 요청 12,882건, 실패 1,347건
평균 응답 시간: 1,842ms

■ 자료 5. 개발팀 메일
보낸 사람: 백엔드팀 정훈
받는 사람: 재고운영팀
제목: 4월 13일 재고 예약 실패 건수 확인 요청

안녕하세요, 백엔드팀 정훈입니다.
4월 13일 재고 예약 API 실패는 1,347건으로 집계되었습니다.
동일 시각에 배치 작업이 실행되어 요청이 몰렸다는 설명을 들었습니다.
배치 실행 시간과 실패 발생 시각을 대조해 주시면 원인 정리에 도움이 됩니다.',
    '자료를 검토해 재고 예약 실패의 원인을 정리하고, 오늘 적용할 조치와 우선순위를 보고서 형식으로 제출하세요.',
    '- 배치 시작 02:00:03에서 종료 02:11:22까지 679초가 걸렸지만, 실패는 오전 9시 이후에 발생해 배치와 시간대가 맞지 않습니다. (자료: "02:11:22 INFO batch.end totalMs=679000")
- 연결 풀이 50개까지 모두 사용된 상태에서 3초 대기 후 실패하고 있어 풀 크기와 대기 시간 설정이 원인입니다. (자료: "pool=active:50/50 waitMs=3000 result=timeout")',
    '388 + 512 + 447 = 1,347
4,215 + 4,690 + 3,977 = 12,882
50 * 3000 = 150000',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '재고 예약 실패와 재시도 폭주 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '모니터링 요약에서 실패가 가장 많았던 시각의 실패 건수를 찾았는가', '512', NULL, 20),
    ('FIND', '배치 로그에서 배치 실행이 끝난 시각을 찾았는가', '02:11:22', NULL, 20),
    ('JUDGE', '재고 예약 실패 원인을 자료 근거로 설명했는가', NULL, '["연결 풀 사용량이 50/50으로 가득 찬 로그를 인용한다", "배치 실행 시각과 실패 발생 시각이 다름을 지적한다", "실패 건수를 시간대별로 합산해 수치를 제시한다"]', 25),
    ('JUDGE', '오늘 적용할 조치와 우선순위를 정했는가', NULL, '["연결 풀 크기나 대기 시간 조정을 먼저 제시한다", "배치 실행 시각을 실패가 적은 시간대로 옮기는 방안을 적는다"]', 20),
    ('JUDGE', '재발 방지 확인 방법을 제시했는가', NULL, '["조치 후 실패 건수를 다시 확인할 시점을 적는다", "배치와 예약 요청이 겹치는 시간을 확인하는 방법을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '장바구니 이탈 알림 발송 배치의 중복 발송과 실패 건수 분석',
    '■ 상황
직원 42명이 일하는 국내 식품 배송 전용 커머스 회사입니다. 장바구니에 상품을 담아둔 고객에게 24시간 안에 구매를 유도하는 알림 메시지를 발송합니다. 최근 사흘 동안 장바구니 알림이 같은 고객에게 두 번 가는 문의가 19건 들어왔습니다. 담당 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 알림 발송 배치 로그
[2026-04-13 07:00 실행분, cart-alert-batch]
07:00:02 INFO batch.start target=cart-abandon mode=full
07:00:03 INFO load.count cartId=88213 userId=u-4471 channel=sms
07:00:03 INFO load.count cartId=88219 userId=u-4471 channel=sms
07:00:05 INFO send.result cartId=88213 template=CART_REMIND_1 result=success provider=TENBIZ
07:00:05 INFO send.result cartId=88219 template=CART_REMIND_1 result=success provider=TENBIZ
07:02:41 WARN duplicate.skip cartId=88213 reason=already_sent_in_window
07:02:41 INFO send.result cartId=88241 template=CART_REMIND_2 result=fail error=too_many_requests remainingRetries=2
07:03:12 INFO batch.end whileSent=1,842 failedCount=7

■ 자료 2. 알림 발송 설정 파일
# cart-alert-service/application.yml (2026-04-11 배포분)
cart:
  alert:
    window-days: 3
    batch-size: 500
    retry-interval-seconds: 60
    max-retries: 3

■ 자료 3. 운영팀 메일
보낸 사람: 운영팀 김유진
받는 사람: 개발팀
제목: 4월 2주 장바구니 알림 발송 건수 확인 요청

안녕하세요, 운영팀입니다.
4월 2주 장바구니 알림 발송 건수가 1,849건으로 집계되었습니다.
발송 대상 장바구니는 1,850개라고 알고 있는데 한 건이 빠진 것 같습니다.
확인 부탁드립니다.

■ 자료 4. 알림 템플릿 변수 목록
[CART_REMIND_1]
- 이름: 장바구니 리마인드 1호
- 조건: 미입금 상태 유지 시간 24시간 경과 고객 대상
- 문구: "담아두신 상품을 {time} 안에 결제하시면delivery free"

[CART_REMIND_2]
- 이름: 장바구니 리마인드 2호
- 조건: 미입금 상태 유지 시간 48시간 경과 고객 대상
- 문구: "장바구니 상품은 48시간 후 삭제됩니다."',
    '자료를 검토해 장바구니 알림이 중복 발송된 원인을 정리하고, 오늘 할 조치와 재발을 막는 방법을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 이미 발송된 장바구니에 대해 중복 발송을 건너뛰었다는 로그가 있어, 같은 장바구니가 배치에서 두 번 로딩되었음을 보여줍니다. (자료: "07:02:41 WARN duplicate.skip cartId=88213 reason=already_sent_in_window")
- 배치 종료 로그의 발송 건수와 운영팀 메일의 집계 1,849건이 달라 어느 쪽을 기준으로 삼을지 판단해야 합니다. (자료: "07:03:12 INFO batch.end whileSent=1,842 failedCount=7")',
    '1,842 + 7 = 1,849
500 * 3 != 1,842',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '장바구니 이탈 알림 발송 배치의 중복 발송과 실패 건수 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배치 종료 로그에서 오늘 처리된 장바구니 알림 발송 건수를 찾았는가', '1,842', NULL, 20),
    ('JUDGE', '중복 발송 원인을 자료 근거로 설명했는가', NULL, '["배치 로그에서 같은 장바구니가 두 번 로딩된 사실을 인용한다", "중복 건너뛰기 로그의 실패 사유를 함께 확인해 중복 발송을 방지하는 로직이 있음을 설명한다", "운영팀 메일의 집계 건수와 배치 로그의 처리 건수를 비교해 차이를 지적한다"]', 35),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["중복 발송을 막는 로직 개선을 먼저 할 일로 제시한다", "실패한 7건에 대한 재발송 여부를 판단하는 기준을 세운다"]', 25),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["장바구니 알림 발송 이력을 조회하는 방법을 안내한다", "설정 파일의 재시도 간격과 최대 재시도 횟수를 함께 검토한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '배치 정산 파일 생성 실패와 미전송 건수 불일치 분석',
    '■ 상황
직원 62명이 일하는 커머스 회사입니다. 매일 새벽에 전날 주문 건을 정산 파일로 만들어 결제대에 보내는데, 이번 주 화요일부터 파일 생성이 실패하고 있습니다. 담당 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 정산 배치 실행 로그
[2026-03-17 정산 배치 실행 로그]

2026-03-17 01:00:03 INFO settle.batch start mode=full target=date=2026-03-16
2026-03-17 01:04:41 WARN settle.batch file=open failed path=/home/other/sftp/2026-03-16.csv reason=No such file or directory
2026-03-17 01:04:41 ERROR settle.batch failed total=18 fileCount=0 deletePath=/home/other/sftp/2026-03-16.csv
2026-03-17 01:11:09 INFO settle.batch start mode=full target=date=2026-03-16
2026-03-17 01:13:22 INFO settle.batch file=create success path=/home/other/sftp/2026-03-16.csv
2026-03-17 01:13:22 INFO settle.batch file=upload size=44592KB timeout=sec=60
2026-03-17 01:14:07 ERROR settle.batch file=upload fail path=/home/other/sftp/2026-03-16.csv status=timeout
2026

■ 자료 2. 전송대 응답 로그
[전송대 응답 로그]

2026-03-17 01:14:07 WARN settle.file.upload timeout path=/home/other/sftp/2026-03-16.csv
2026-03-17 01:14:07 ERROR settle.file.upload fail path=/home/other/sftp/2026-03-16.csv
2026-03-17 01:14:08 WARN settle.file.upload timeout path=/home/other/sftp/2026-03-16.csv
2026-03-17 01:14:08 ERROR settle.file.upload fail path=/home/other/sftp/2026-03-16.csv
2026-03-17 01:14:09 WARN settle.file.upload timeout path=/home/other/sftp/2026-03-16.csv
2026-03-17 01:14:09 ERROR settle.file.upload fail path=/home/other/sftp/2026-03-16.csv
2026-03-17 01:14:10 WARN settle.file.upload timeout path=/home/other/sftp/2026-03-16.csv
2026-03-17 01:14:10 ERROR settle.file.upload fail path=/home/other/s

■ 자료 3. 배치 설정 파일
# settle-batch/application.yml (3월 4일 배포본)
settle:
  file:
    dir: /home/other/sftp
    delete: true
  upload:
    timeout: sec=60
  retry:
    count: 3
    interval: sec=10',
    '자료를 검토해 정산 파일 생성이 실패한 원인을 정리하고, 오늘 할 조치와 재발을 막는 방법을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 전송대 경로에 파일이 없어 생성이 실패했습니다. (자료: "2026-03-17 01:04:41 WARN settle.batch file=open failed path=/home/other/sftp/2026-03-16.csv reason=No such file or directory")
- 업로드가 60초 제한을 넘겨 실패했습니다. (자료: "2026-03-17 01:14:07 ERROR settle.file.upload fail path=/home/other/sftp/2026-03-16.csv")',
    '44592 / 60 = 743.2
18 != 0',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '배치 정산 파일 생성 실패와 미전송 건수 불일치 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배치 설정에서 업로드 제한 시간을 찾았는가', '60', NULL, 25),
    ('JUDGE', '정산 파일 생성이 실패한 원인을 자료 근거로 설명했는가', NULL, '["전송대 경로에 파일이 없어 생성이 실패했다는 로그를 근거로 든다", "업로드가 60초 제한을 넘겨 실패했다는 로그를 근거로 든다", "배치 설정의 업로드 제한 시간과 재시도 간격을 함께 인용한다"]', 35),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["전송대 경로 확인을 먼저 할 일로 제시한다", "업로드 제한 시간을 늘리는 방법을 제안한다"]', 20),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["전송대 경로와 파일 존재 여부를 확인하는 방법을 적는다", "업로드 제한 시간을 조정할 때 확인할 시점을 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '포인트 적립 배치의 중복 지급과 실패 건수 불일치 분석',
    '■ 상황
직원 32명이 일하는 커머스 회사로, 구매 금액의 2%를 포인트로 적립해 주는 배치 작업을 운영합니다. 지난주 화요일 오후부터 "적립금이 두 번 들어왔다", "정산 후 포인트가 맞지 않는다"는 문의가 사흘 동안 63건 접수되었고, 고객지원팀이 정정 요청을 계속 올리고 있습니다. 담당 백엔드 팀이 원인을 찾기 위해 스케줄러 로그, 시간대별 적립 집계, 배치 설정 파일, 운영팀 메일, 포인트 정책 회의록을 모았습니다.

■ 자료 1. 스케줄러 실행 로그
[scheduler] 2024-11-12 13:00:00.412 [INFO ] PointAccumulationJob started, batchId=PA-20241112-13
[scheduler] 2024-11-12 13:00:00.588 [INFO ] 대상 회원 수 28400명, 적립 대상 건수 28400건 조회 완료
[scheduler] 2024-11-12 13:58:41.207 [INFO ] PointAccumulationJob finished, batchId=PA-20241112-13, success=28396, fail=4
[scheduler] 2024-11-12 14:00:00.395 [INFO ] PointAccumulationJob started, batchId=PA-20241112-14
[scheduler] 2024-11-12 14:03:17.664 [WARN ] point_ledger insert 실패, key=PA-20241112-14, retry attempt 3/5
[scheduler] 2024-11-12 14:03:52.981 [WARN ] point_ledger insert 실패, key=PA-20241112-14, retry attempt 5/5
[scheduler] 2024-11-12 14:07:22.530 [INFO ] PointAccumulationJob finished, batchId=PA-20241

■ 자료 2. 시간대별 적립 집계 표
집계 시각(2024-11-12, KST)
13시대 | 대상 28400건 | 성공 28396건 | 실패 4건
14시대 | 대상 30120건 | 성공 29793건 | 실패 327건
15시대 | 대상 27720건 | 성공 27684건 | 실패 36건
합계 | 대상 86240건 | 성공 85873건 | 실패 367건
비고: 집계는 point_ledger 테이블의 상태값으로 분리해 세었습니다.

■ 자료 3. 배치 설정 파일 조각
point-accumulation:
  cron: "0 0 * * * ?"
  batch-size: 500
  retry:
    max-attempts: 3
    backoff-millis: 200
  idempotency:
    key-ttl-seconds: 3600
  cache:
    member-point-cache:
      enabled: true
      expire-after-seconds: 900

■ 자료 4. 운영팀 메일
발신: support-lead@ Example? 
수신: backend-team
제목: [정정 요청] 11월 12일 포인트 중복 적립 건 정리

안녕하세요, 백엔드 팀입니다.
11월 12일 13시대부터 15시대 사이에 적립 요청이 실패한 건은 총 412건으로 집계되었고, 이 중 367건은 고객지원팀이 재입금을 요청받은 상태입니다.
고객 문의는 사흘 동안 63건 접수되었고, 같은 회원에서 "적립금이 두 번 들어왔다"는 문의가 21건입니다.
정산 마감일이 이번 주 금요일이라 화요일 이전 건까지 확인이 필요합니다.

■ 자료 5. 포인트 정책 회의록 원문
일시: 2024-11-07 10:00
참석: 백엔드 3명, 고객지원 2명, 데이터 1명
- 적립 확정 시점은 결제 완료 이벤트 수신 후 배치 실행 시점으로 통일합니다.
- 회원 포인트 캐시는 15분 주기로 갱신하고, 배치 실패 시 캐시를 즉시 무효화하지 않는 방향으로 갑니다.
- 멱등 키는 1시간 동안만 유지하도록 했습니다. 그 이후 같은 요청이 들어오면 새 적립 건으로 처리됩니다.
- 실패 건은 다음 배치에서 자동 재시도하지 않고, 정정은 고객지원 요청으로만 처리합니다.',
    '자료를 검토해 포인트 적립 실패와 중복 지급이 발생한 원인을 자료에 적힌 수치와 함께 정리하고, 오늘 취할 조치와 우선순위를 정해 보고서 한 부를 제출하세요. 보고서에는 문제의 원인, 확인한 근거(자료별 수치 인용), 즉시 조치와 재발 방지 대책, 정정 작업의 범위와 순서를 포함해야 합니다.',
    '- 설정 파일의 재시도 허용 횟수와 로그에 남은 시도 횟수가 달라, 실제 실행 정책이 설정과 다르게 동작하고 있음을 보여 준다. (자료: "retry attempt 5/5")
- 메일의 실패 건수와 시간대별 표의 실패 합계가 달라, 어느 집계를 기준으로 정정 범위를 정할지 판단해야 한다. (자료: "적립 요청이 실패한 건은 총 412건으로 집계되었고")
- 캐시 만료 주기가 회의록에서 말한 15분과 일치하는지, 그리고 배치 실패 후 캐시 무효화 정책과 함께 중복 적립 가능성을 판단하는 근거가 된다. (자료: "expire-after-seconds: 900")',
    '28400 - 28396 = 4
30120 - 29793 = 327
27720 - 27684 = 36
4 + 327 + 36 = 367
367 != 412
28400 + 30120 + 27720 = 86240',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '포인트 적립 배치의 중복 지급과 실패 건수 불일치 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '14시대에 적립에 실패한 건수를 답하세요.', '327', NULL, 20),
    ('FIND', '배치 설정 파일에 적힌 캐시 만료 시간을 초 단위로 답하세요.', '900', NULL, 15),
    ('JUDGE', '적립 실패와 중복 지급이 함께 발생한 원인을 자료의 수치로 설명했는가', NULL, '["14시대 실패 327건과 13·15시대의 실패 건수를 함께 인용해 실패가 한 시간대에 집중되어 있다고 설명한다", "멱등 키 유지 시간과 캐시 만료 주기를 근거로 중복 적립이 가능한 구조를 지적한다", "설정 파일의 재시도 횟수와 로그에 남은 시도 횟수가 서로 다른 점을 근거로 제시한다"]', 20),
    ('JUDGE', '메일의 실패 집계와 표의 실패 합계를 비교하고 그 차이를 정정 범위에 반영했는가', NULL, '["메일에 적힌 412건과 표의 실패 합계 367건을 모두 언급한다", "두 수치가 어떻게 다른지를 정정 대상 건수 산정에 반영한다"]', 15),
    ('JUDGE', '즉시 조치와 재발 방지 대책의 우선순위를 정해 제시했는가', NULL, '["중복 지급을 막기 위한 멱등 키 유지 시간 연장 또는 캐시 무효화 조치 중 하나를 구체적으로 제시한다", "정정 작업의 범위와 순서를 시간대 또는 건수 기준으로 나열한다", "재시도 정책과 배치 실패 시 처리 방식을 조정하는 방안을 제시한다"]', 15),
    ('JUDGE', '정답 하나만 고르지 않고 근거와 가정을 함께 썼는가', NULL, '["자료에서 확인되지 않는 수치를 만들어 내지 않는다", "가정인 부분을 가정이라고 밝히고 근거 수치가 함께 적혀 있다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 백엔드 / 고급 (6개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '실시간 알림 서버의 연결 수 한도와 증설 계획 검토',
    '■ 상황
동시 접속 30만 명 규모의 직원 91명 규모의 스포츠 중계 문자 서비스 회사입니다. 지난 주말 결승전 때 실시간 알림이 끊겼다는 문의가 620건 들어왔습니다. 백엔드 팀이 알림 서버의 연결 한도와 다음 경기 대비 증설 계획을 검토하려고 아래 자료를 모았습니다.

■ 자료 1. 알림 서버 구성
[실시간 알림 서버 구성, 2026-06-13 기준]

항목 | 값
서버 대수 | 12
서버 한 대의 연결 한도 | 20,000
서버 한 대의 파일 열기 한도 설정 | 16,384

■ 자료 2. 결승전 시간대 연결 기록
[2026-06-13 결승전 연결 기록]

시각 | 연결 시도 수 | 연결된 수
19:50 | 140,000 | 140,000
20:00 | 265,000 | 196,608
20:10 | 288,000 | 196,608
거절된 연결의 오류: 열 수 있는 파일 수를 넘음

■ 자료 3. 다음 경기 대비 증설 계획서
[6월 27일 경기 대비 증설 계획]

- 예상 최대 연결 수: 360,000
- 서버를 18대로 늘립니다.
- 계산: 18대에 연결 한도 20,000을 곱하면 360,000이라 충분합니다.
- 서버 설정은 그대로 둡니다.

■ 자료 4. 알림 서버 운영 기준
[알림 서버 운영 기준]

- 연결 하나는 파일 하나를 엽니다.
- 서버의 파일 열기 한도는 연결 한도보다 크게 둡니다.
- 예상 최대 연결 수보다 20% 넉넉하게 준비합니다.

■ 자료 5. 서버 설정 변경 이력
[변경 이력]

2025-12-02 연결 한도를 10,000에서 20,000으로 올림
2025-12-02 파일 열기 한도는 바꾸지 않음
2026-01 ~ 2026-05 최대 동시 연결 150,000 이하',
    '자료를 검토해 결승전 때 연결이 거절된 원인을 계산으로 설명하고, 증설 계획서의 계산이 맞는지와 필요한 준비를 기술 보고서로 작성하세요.',
    '- 파일 열기 한도가 연결 한도보다 작아 서버 한 대가 실제로 받을 수 있는 연결은 이 값까지입니다. (자료: "서버 한 대의 파일 열기 한도 설정 | 16,384")
- 연결된 수가 파일 열기 한도에 서버 대수를 곱한 값에서 멈췄습니다. (자료: "20:00 | 265,000 | 196,608")
- 설정을 그대로 두면 서버를 늘려도 계획서의 계산만큼 연결을 받지 못합니다. (자료: "- 서버 설정은 그대로 둡니다.")',
    '12 * 16,384 = 196,608
16,384 < 20,000
265,000 - 196,608 = 68,392
18 * 16,384 = 294,912
294,912 < 360,000
18 * 20,000 = 360,000',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '실시간 알림 서버의 연결 수 한도와 증설 계획 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '서버 구성에서 서버 한 대의 파일 열기 한도 값을 찾았는가', '16,384', NULL, 15),
    ('FIND', '연결 기록에서 20시 이후 연결된 수가 멈춘 값을 찾았는가', '196,608', NULL, 10),
    ('JUDGE', '연결이 거절된 원인을 계산으로 설명했는가', NULL, '["서버 대수와 파일 열기 한도를 곱해 실제로 받을 수 있는 연결 수를 구한다", "그 값이 연결 기록에서 멈춘 값과 같다는 점을 보인다", "파일 열기 한도가 연결 한도보다 작다는 점을 운영 기준과 견준다"]', 25),
    ('JUDGE', '증설 계획서의 계산을 검증했는가', NULL, '["설정을 그대로 두었을 때 18대가 받을 수 있는 연결 수를 계산한다", "그 값이 예상 최대 연결 수에 못 미친다는 점을 보인다"]', 25),
    ('JUDGE', '필요한 준비를 제안했는가', NULL, '["파일 열기 한도를 연결 한도보다 크게 올린다", "운영 기준의 여유분까지 넣어 필요한 대수를 다시 계산한다", "경기 전에 부하 시험으로 확인한다"]', 15),
    ('JUDGE', '문제가 늦게 드러난 이유를 짚었는가', NULL, '["그동안 최대 동시 연결이 한도에 못 미쳤다는 이력을 든다", "설정을 바꿀 때 함께 확인할 항목을 제안한다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '포인트 잔액과 적립 사용 내역 합계의 대사 분석',
    '■ 상황
회원 220만 명인 직원 102명 규모의 주유 할인 멤버십 회사입니다. 분기 회계 감사에서 회원 포인트 잔액의 합계가 적립과 사용 내역으로 계산한 값과 다르다는 지적을 받았습니다. 백엔드 팀이 포인트 처리 기록을 조사하며 아래 자료를 모았습니다.

■ 자료 1. 포인트 대사 집계
[2026년 2분기 포인트 대사, 단위: 포인트]

항목 | 값
분기 초 잔액 합계 | 840,000,000
분기 중 적립 합계 | 312,000,000
분기 중 사용 합계 | 276,000,000
분기 말 잔액 합계(회원 표) | 882,400,000

■ 자료 2. 포인트 사용 취소 처리 코드
// point/CancelService.java (2026-04-08 배포)
@Transactional
public void cancelUse(long useId) {
    PointUse use = useRepository.findById(useId);
    member.addBalance(use.getAmount());
    // 사용 내역의 상태 변경은 정산 배치에서 처리
}

■ 자료 3. 사용 취소 요청 집계
[2026년 2분기 포인트 사용 취소]

항목 | 값
사용 취소 요청 건수 | 21,300
취소로 회원에게 돌려준 포인트 합계 | 6,400,000
사용 내역 표에서 취소 상태로 바뀐 건수 | 0

■ 자료 4. 정산 배치 실행 기록
[point-settle 배치 실행 기록]

2026-04-08 사용 취소 상태 반영 단계 추가 예정으로 기록
2026-04-09 ~ 2026-06-30 해당 단계 실행 기록 없음
비고: 단계 추가 작업이 일정에서 빠짐

■ 자료 5. 포인트 회계 기준
[포인트 회계 기준]

- 분기 말 잔액은 분기 초 잔액에 적립을 더하고 사용을 뺀 값과 같아야 합니다.
- 사용이 취소되면 사용 내역에서 그 금액을 뺍니다.
- 차이가 생기면 원인을 건별로 밝힙니다.',
    '자료를 검토해 포인트 잔액이 내역 합계와 다른 원인을 숫자로 설명하고, 내역을 어떻게 바로잡을지와 처리 방식의 개선안을 기술 보고서로 작성하세요.',
    '- 회원 표의 잔액이 내역으로 계산한 값보다 640만 포인트 많습니다. (자료: "분기 말 잔액 합계(회원 표) | 882,400,000")
- 사용 취소 때 잔액만 돌려주고 사용 내역은 고치지 않아 내역의 사용 합계가 실제보다 많게 남았습니다. (자료: "// 사용 내역의 상태 변경은 정산 배치에서 처리")
- 내역을 고치기로 한 배치 단계가 만들어지지 않아 한 번도 실행되지 않았습니다. (자료: "2026-04-09 ~ 2026-06-30 해당 단계 실행 기록 없음")',
    '840,000,000 + 312,000,000 - 276,000,000 = 876,000,000
882,400,000 - 876,000,000 = 6,400,000
276,000,000 - 6,400,000 = 269,600,000',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '포인트 잔액과 적립 사용 내역 합계의 대사 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '대사 집계에서 회원 표의 분기 말 잔액 합계를 찾았는가', '882,400,000', NULL, 15),
    ('FIND', '취소 집계에서 취소로 회원에게 돌려준 포인트 합계를 찾았는가', '6,400,000', NULL, 10),
    ('JUDGE', '잔액과 내역 합계의 차이를 계산했는가', NULL, '["분기 초 잔액에 적립을 더하고 사용을 빼 계산상 잔액을 구한다", "회원 표의 잔액과의 차이를 구한다", "그 차이가 취소로 돌려준 포인트 합계와 같다는 점을 보인다"]', 25),
    ('JUDGE', '원인을 코드와 배치 기록으로 설명했는가', NULL, '["취소 때 잔액만 고치는 코드를 든다", "사용 내역을 고치는 배치 단계가 실행되지 않았다는 기록을 든다"]', 20),
    ('JUDGE', '내역을 어떻게 바로잡을지 정했는가', NULL, '["취소된 사용 건의 상태를 바꿔 사용 합계를 다시 계산한다", "바로잡은 사용 합계로 대사가 맞는지 확인한다"]', 20),
    ('JUDGE', '처리 방식의 개선안을 냈는가', NULL, '["잔액 변경과 내역 변경을 한 번의 처리로 묶는다", "대사를 분기가 아니라 더 자주 한다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '상품 검색 색인 배치 실행 기록 분석',
    '■ 상황
상품 200만 개를 다루는 직원 98명 규모의 종합 쇼핑몰 회사입니다. 최근 검색 결과에 같은 상품이 두 번 나오거나 품절 상품이 다시 보인다는 문의가 2주 동안 58건 들어왔습니다. 백엔드 팀이 변경된 상품을 검색 색인에 반영하는 배치를 조사하며 아래 자료를 모았습니다.

■ 자료 1. 색인 배치 일정 설정
# search-indexer/schedule.yml (2026-05-18 수정)
job: incremental-index
interval-seconds: 600
allow-overlap: true
batch-size: 2,000

■ 자료 2. 색인 배치 실행 기록
[incremental-index 실행 기록, 2026-06-08 오후]

시작 시각 | 걸린 시간(초) | 처리 건수
14:00:00 | 840 | 32,000
14:10:00 | 840 | 32,000
14:20:00 | 840 | 32,000
세 번의 처리 건수 합계: 96,000

■ 자료 3. 상품 변경 기록 집계
[상품 데이터베이스 변경 집계, 2026-06-08 14:00 ~ 14:30]

항목 | 값
변경된 상품 수 | 64,000
이 중 품절로 바뀐 상품 수 | 5,200

■ 자료 4. 색인 배치 설계 문서
[검색 색인 배치 설계]

- 배치 한 번은 300초 안에 끝나야 합니다.
- 앞선 실행이 끝나지 않았으면 다음 실행은 건너뜁니다.
- 한 상품은 한 번의 실행에서만 처리합니다.

■ 자료 5. 5월 18일 변경 메모
[변경 메모]

- 상품 수가 늘어 배치가 자주 건너뛰어져 반영이 늦다는 의견이 있었습니다.
- 건너뛰지 않도록 겹쳐 실행하는 것을 허용했습니다.
- 처리 건수가 맞는지는 확인하지 않았습니다.',
    '자료를 검토해 검색 결과가 잘못 보이는 원인을 실행 기록의 숫자로 설명하고, 배치를 어떻게 고칠지와 이미 잘못 색인된 상품의 처리 방안을 기술 보고서로 작성하세요.',
    '- 앞선 실행이 끝나기 전에 다음 실행이 시작되어 같은 상품을 두 실행이 함께 처리합니다. (자료: "allow-overlap: true")
- 한 번 실행에 걸리는 시간이 실행 간격보다 길어 실행이 항상 겹칩니다. (자료: "14:00:00 | 840 | 32,000")
- 처리 건수 합계가 실제로 변경된 상품 수보다 많아 일부 상품이 여러 번 처리되었습니다. (자료: "세 번의 처리 건수 합계: 96,000")',
    '840 > 600
840 - 600 = 240
32,000 + 32,000 + 32,000 = 96,000
96,000 - 64,000 = 32,000
840 > 300',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '상품 검색 색인 배치 실행 기록 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '실행 기록에서 배치 한 번에 걸린 시간을 찾았는가', '840', NULL, 15),
    ('FIND', '실행 기록에서 세 번의 처리 건수 합계를 찾았는가', '96,000', NULL, 15),
    ('JUDGE', '원인을 실행 기록의 숫자로 설명했는가', NULL, '["걸린 시간과 실행 간격을 견줘 실행이 겹친다는 점을 보인다", "처리 건수 합계에서 변경된 상품 수를 빼 겹쳐 처리된 건수를 구한다", "겹쳐 실행을 허용한 설정을 원인으로 든다"]', 25),
    ('JUDGE', '설계 문서와 현재 상태를 견주었는가', NULL, '["걸린 시간이 설계의 제한 시간을 넘는다는 점을 짚는다", "앞선 실행이 끝나지 않으면 건너뛴다는 설계가 바뀐 경위를 든다"]', 15),
    ('JUDGE', '배치를 어떻게 고칠지 제안했는가', NULL, '["겹쳐 실행을 막으면서 반영이 늦어지지 않게 하는 방법을 적는다", "한 번에 걸리는 시간을 줄이는 방법을 적는다", "고친 뒤 처리 건수를 변경 건수와 대조한다"]', 20),
    ('JUDGE', '잘못 색인된 상품의 처리 방안을 냈는가', NULL, '["품절로 바뀐 상품부터 다시 색인한다", "중복으로 들어간 상품을 찾는 방법을 적는다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '결제 대행사 호출 폭주 원인 분석',
    '■ 상황
하루 결제 40만 건을 처리하는 직원 115명 규모의 모바일 상품권 회사입니다. 지난 목요일 결제 대행사 응답이 잠시 느려진 뒤 대행사로부터 호출이 너무 많아 차단했다는 통보를 받았고, 결제가 25분 동안 막혔습니다. 백엔드 팀이 호출 경로를 살펴보려고 아래 자료를 모았습니다.

■ 자료 1. 계층별 재시도 설정
[결제 경로 재시도 설정, 2026-06-01 기준]

계층 | 한 요청의 최대 시도 횟수
앱(고객 기기) | 3
결제 서버 | 3
대행사 연동 모듈 | 2

■ 자료 2. 장애 구간 호출 집계
[2026-06-11 20:10 ~ 20:11, 1분 집계]

항목 | 값
고객이 누른 결제 요청 수 | 2,500
대행사로 나간 호출 수 | 45,000
대행사가 거절한 호출 수 | 35,000

■ 자료 3. 결제 대행사 연동 계약서 발췌
[연동 계약서 발췌]

- 분당 호출 한도는 10,000건입니다.
- 한도를 넘는 호출이 1분 넘게 이어지면 연동을 일시 차단합니다.
- 차단은 대행사 담당자가 확인한 뒤 풉니다.

■ 자료 4. 재시도 설계 문서
[재시도 설계, 2025-10]

- 재시도는 결제 서버 한 곳에서만 합니다.
- 다시 시도할 때마다 기다리는 시간을 두 배로 늘립니다.
- 대행사 오류가 이어지면 일정 시간 호출을 멈춥니다.

■ 자료 5. 6월 1일 변경 내역
[변경 내역]

- 결제 실패 문의를 줄이려고 앱과 연동 모듈에도 재시도를 넣었습니다.
- 기다리는 시간 없이 바로 다시 시도합니다.
- 설계 문서는 고치지 않았습니다.',
    '자료를 검토해 대행사 호출이 폭주한 원인을 계산으로 설명하고, 재시도 설정을 어떻게 고칠지와 대행사에 전달할 재발 방지 내용을 기술 보고서로 작성하세요.',
    '- 고객 요청 한 건이 세 계층의 재시도를 거치며 최대 18번의 호출로 불어났습니다. (자료: "대행사로 나간 호출 수 | 45,000")
- 설계는 한 곳에서만 재시도하게 했는데 세 곳에서 겹쳐 재시도하게 바뀌었습니다. (자료: "- 결제 실패 문의를 줄이려고 앱과 연동 모듈에도 재시도를 넣었습니다.")
- 기다리지 않고 다시 시도해 느려진 대행사에 호출이 한꺼번에 몰렸습니다. (자료: "- 기다리는 시간 없이 바로 다시 시도합니다.")',
    '3 * 3 * 2 = 18
2,500 * 18 = 45,000
45,000 > 10,000
45,000 - 35,000 = 10,000
2,500 * 3 = 7,500
7,500 < 10,000',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '결제 대행사 호출 폭주 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '호출 집계에서 1분 동안 대행사로 나간 호출 수를 찾았는가', '45,000', NULL, 15),
    ('FIND', '계약서에서 분당 호출 한도를 찾았는가', '10,000', NULL, 15),
    ('JUDGE', '호출이 폭주한 원인을 계산으로 설명했는가', NULL, '["세 계층의 시도 횟수를 곱해 요청 한 건이 몇 번의 호출이 되는지 구한다", "고객 요청 수에 그 값을 곱해 집계의 호출 수와 견준다", "호출 수가 계약의 한도를 넘는다는 점을 보인다"]', 25),
    ('JUDGE', '설계와 달라진 점을 짚었는가', NULL, '["재시도를 한 곳에서만 한다는 설계 문서를 인용한다", "기다리는 시간 없이 다시 시도하게 바뀐 변경 내역을 든다"]', 15),
    ('JUDGE', '재시도 설정을 어떻게 고칠지 제안했는가', NULL, '["재시도를 결제 서버 한 곳으로 모았을 때의 최대 호출 수를 계산한다", "그 값이 한도 안이라는 점을 보인다", "기다리는 시간을 늘려 가는 방식과 호출을 멈추는 장치를 되살린다"]', 20),
    ('JUDGE', '대행사에 전달할 내용을 정리했는가', NULL, '["원인과 고친 설정을 숫자로 설명한다", "다시 한도를 넘지 않게 하는 장치를 적는다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '알림 발송 대기열 적체 원인과 처리 용량 재산정',
    '■ 상황
가입자 300만 명에게 배송 알림을 보내는 직원 120명 규모의 택배 조회 앱 회사입니다. 지난 화요일 저녁부터 알림이 한 시간 넘게 늦게 온다는 문의가 사흘 동안 64건 들어왔습니다. 백엔드 팀은 알림 대기열을 읽는 처리기 쪽을 조사하며 아래 자료를 모았습니다.

■ 자료 1. 대기열 감시 화면 기록
[notify-queue 감시 기록, 2026-06-09]

시각 | 초당 유입 | 초당 처리 | 쌓인 건수
19:00 | 1,200 | 1,000 | 0
19:10 | 1,200 | 1,000 | 120,000
19:20 | 1,200 | 1,000 | 240,000
19:30 | 1,200 | 1,000 | 360,000

■ 자료 2. 알림 처리기 배포 설정
# notify-consumer/deploy.yml (2026-06-02 배포)
replicas: 4
consumer:
  batch-size: 50
  max-per-second: 250
  ack-mode: manual
resources:
  cpu: 2
  memory: 4Gi

■ 자료 3. 알림 시스템 설계 문서
[알림 시스템 설계, 2025-09 작성]

- 저녁 최대 유입은 초당 1,200건으로 가정합니다.
- 처리기 한 대는 초당 250건을 처리합니다.
- 처리기는 6대를 띄워 초당 1,500건을 처리할 수 있게 합니다.
- 쌓인 건수가 60,000건을 넘으면 담당자에게 경보를 보냅니다.

■ 자료 4. 6월 2일 배포 변경 내역
[변경 내역]

- 서버 비용 절감 요청에 따라 처리기 수를 줄였습니다.
- 경보 기준은 600,000건으로 올렸습니다.
- 변경 승인: 플랫폼팀 문정호
- 부하 시험: 생략',
    '자료를 검토해 알림이 늦어지는 원인을 처리 용량 계산으로 설명하고, 처리기 수와 경보 기준을 어떻게 바꿀지 제안하는 기술 보고서를 작성하세요.',
    '- 배포된 처리기 수가 설계 문서의 6대보다 적어 처리 용량이 유입량에 못 미칩니다. (자료: "replicas: 4")
- 경보 기준이 설계 값의 열 배로 올라가 적체가 30분 넘게 이어져도 경보가 울리지 않았습니다. (자료: "- 경보 기준은 600,000건으로 올렸습니다.")
- 유입과 처리의 차이가 10분마다 120,000건씩 그대로 쌓이고 있습니다. (자료: "19:10 | 1,200 | 1,000 | 120,000")',
    '250 * 4 = 1,000
1,000 < 1,200
250 * 6 = 1,500
(1,200 - 1,000) * 60 * 10 = 120,000
600,000 / 60,000 = 10',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '알림 발송 대기열 적체 원인과 처리 용량 재산정')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배포 설정에서 처리기 한 대의 초당 최대 처리 건수를 찾았는가', '250', NULL, 15),
    ('FIND', '변경 내역에서 새로 정한 경보 기준 건수를 찾았는가', '600,000', NULL, 15),
    ('JUDGE', '알림이 늦어지는 원인을 처리 용량 계산으로 설명했는가', NULL, '["처리기 수와 한 대의 처리 건수를 곱해 현재 처리 용량을 구한다", "그 값이 저녁 최대 유입보다 작다는 점을 보인다", "감시 기록의 쌓인 건수가 계산과 맞는다는 점을 확인한다"]', 25),
    ('JUDGE', '설계와 배포 설정이 달라진 경위를 짚었는가', NULL, '["설계 문서의 처리기 수와 배포 설정을 나란히 인용한다", "부하 시험을 생략했다는 변경 내역을 든다"]', 15),
    ('JUDGE', '처리기 수와 경보 기준을 어떻게 바꿀지 제안했는가', NULL, '["유입량을 감당하는 처리기 수를 계산해 제시한다", "경보 기준을 설계 값 수준으로 되돌리는 안을 적는다", "비용 절감 요청과 어떻게 절충할지 적는다"]', 20),
    ('JUDGE', '이미 쌓인 알림의 처리 방침을 정했는가', NULL, '["쌓인 건수를 줄이는 데 걸리는 시간을 추정한다", "너무 늦은 알림을 보낼지 버릴지 기준을 적는다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '예약 서버 증설 뒤 데이터베이스 연결 거부 원인 분석',
    '■ 상황
전국 병원 1,800곳의 진료 예약을 중계하는 직원 90명 규모의 의료 예약 서비스 회사입니다. 지난주 예약 서버를 늘린 뒤로 월요일 오전마다 예약 저장이 실패한다는 병원 문의가 이틀 동안 31건 들어왔습니다. 백엔드 팀은 데이터베이스 연결 구간을 조사하며 아래 자료를 모았습니다.

■ 자료 1. 예약 서버 연결 설정
# booking-api/datasource.yml (2026-05-04 배포)
datasource:
  url: jdbc:postgresql://booking-db.internal:5432/booking
  pool:
    maximum-size: 40
    minimum-idle: 10
    connection-timeout-ms: 3000

■ 자료 2. 데이터베이스 서버 설정과 상태
[booking-db 설정 발췌]
max_connections = 200
superuser_reserved_connections = 3

[2026-05-11 09:05 상태 조회]
active = 172
idle = 25
waiting = 14

■ 자료 3. 서버 증설 작업 기록
[배포 관리 기록]

2026-04-27 booking-api 인스턴스 4대 운영 중
2026-05-04 월요일 오전 부하 대응으로 인스턴스 6대로 증설
2026-05-04 증설 승인: 인프라팀 서경민
비고: 데이터베이스 설정은 변경하지 않음

■ 자료 4. 예약 저장 실패 로그
[booking-api 오류 로그, 2026-05-11]

09:04:51 ERROR booking.save hospital=H-1042 cause=connection_timeout waitMs=3000
09:05:02 ERROR booking.save hospital=H-0871 cause=too_many_clients
09:05:02 ERROR booking.save hospital=H-1310 cause=too_many_clients
09:05:40 ERROR booking.save hospital=H-0455 cause=connection_timeout waitMs=3000
09:10:00 INFO summary window=09:00~09:10 saveFailed=148

■ 자료 5. 증설 검토 회의록
일시: 2026-04-30 14:00
참석: 백엔드 3명, 인프라 2명

- 인스턴스 4대 기준 연결 수는 160개로 데이터베이스 한도 안이라고 정리했습니다.
- 증설 뒤 연결 수는 따로 계산하지 않았습니다.
- 월요일 오전 부하만 넘기면 된다는 의견으로 증설을 결정했습니다.',
    '자료를 검토해 예약 저장이 실패하는 원인을 숫자로 설명하고, 이번 주 월요일 전에 할 조치와 장기 개선안을 구분해 기술 보고서를 작성하세요.',
    '- 인스턴스가 6대가 되면서 연결 풀 합계가 데이터베이스 한도를 넘게 되었습니다. (자료: "2026-05-04 월요일 오전 부하 대응으로 인스턴스 6대로 증설")
- 회의에서는 증설 전 대수로만 계산해 증설 뒤 연결 수를 확인하지 않았습니다. (자료: "- 인스턴스 4대 기준 연결 수는 160개로 데이터베이스 한도 안이라고 정리했습니다.")
- 장애 시각에 사용 중인 연결과 쉬는 연결을 더하면 한도에서 관리자 예약분을 뺀 값에 닿아 있습니다. (자료: "active = 172")',
    '40 * 4 = 160
40 * 6 = 240
240 > 200
172 + 25 = 197
200 - 3 = 197',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '백엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '예약 서버 증설 뒤 데이터베이스 연결 거부 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '데이터베이스 서버 설정에서 최대 연결 수 값을 찾았는가', '200', NULL, 15),
    ('FIND', '오류 로그 요약에서 10분 동안의 저장 실패 건수를 찾았는가', '148', NULL, 15),
    ('JUDGE', '저장 실패 원인을 숫자로 설명했는가', NULL, '["인스턴스 수와 풀 크기를 곱해 증설 뒤 최대 연결 수를 구한다", "그 값이 데이터베이스 최대 연결 수를 넘는다는 점을 보인다", "상태 조회의 사용 중 연결과 쉬는 연결 합계를 근거로 든다"]', 25),
    ('JUDGE', '증설 결정 과정의 빈틈을 짚었는가', NULL, '["회의록이 증설 전 대수로만 계산했다는 점을 인용한다", "데이터베이스 설정을 바꾸지 않았다는 작업 기록을 든다"]', 15),
    ('JUDGE', '월요일 전에 할 조치를 정했는가', NULL, '["풀 크기를 줄이거나 인스턴스 수를 조정해 합계를 한도 안으로 맞춘다", "조정한 값으로 다시 계산한 연결 수를 적는다", "병원에 안내할 내용을 적는다"]', 20),
    ('JUDGE', '장기 개선안을 제안했는가', NULL, '["연결을 모아 주는 중간 계층이나 한도 조정 같은 방안을 든다", "증설할 때 연결 수를 함께 검토하는 절차를 제안한다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 프론트엔드 / 초급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '회원 가입 화면의 필수 동의 항목 점검',
    '■ 상황
직원 29명이 일하는 가계부 앱 회사입니다. 광고 수신에 동의한 적이 없는데 광고 알림이 온다는 고객 민원이 이번 달에 11건 들어왔습니다. 프론트엔드 담당자가 회원 가입 화면의 동의 항목을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 가입 화면 동의 항목 코드
<!-- signup/agreements.html (2026-05-06 배포) -->
<label><input type="checkbox" name="terms" required> 이용 약관 동의(필수)</label>
<label><input type="checkbox" name="privacy" required> 개인정보 처리 동의(필수)</label>
<label><input type="checkbox" name="marketing" checked> 광고 수신 동의(선택)</label>
<button type="submit">가입하기</button>

■ 자료 2. 동의 화면 운영 기준
[동의 화면 운영 기준]

- 선택 동의 항목은 처음에 체크하지 않은 상태로 보여 줍니다.
- 필수 항목과 선택 항목을 구분해 적습니다.
- 모두 동의 단추는 선택 항목까지 한꺼번에 체크하지 않습니다.

■ 자료 3. 가입자 동의 현황
[가입자 광고 수신 동의 현황]

기간 | 가입자 수 | 광고 수신에 동의한 가입자 수
4월 | 6,000 | 1,500
5월 6일 이후 한 달 | 6,400 | 5,888',
    '자료를 검토해 동의하지 않은 고객에게 광고 알림이 간 원인을 정리하고, 화면을 어떻게 고칠지와 이미 가입한 고객에 대한 조치를 적은 글을 작성하세요.',
    '- 선택 항목인 광고 수신 동의가 처음부터 체크된 상태로 보여 운영 기준과 반대입니다. (자료: "<label><input type="checkbox" name="marketing" checked> 광고 수신 동의(선택)</label>")
- 배포 뒤 광고 수신 동의 비율이 4분의 1에서 10분의 9 넘게 뛰었습니다. (자료: "5월 6일 이후 한 달 | 6,400 | 5,888")',
    '1,500 / 6,000 = 25%
5,888 / 6,400 = 92%
5,888 / 6,400 > 1,500 / 6,000',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '회원 가입 화면의 필수 동의 항목 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '동의 현황에서 배포 뒤 한 달 동안 광고 수신에 동의한 가입자 수를 찾았는가', '5,888', NULL, 25),
    ('JUDGE', '원인을 자료 근거로 설명했는가', NULL, '["광고 수신 동의가 미리 체크된 코드를 든다", "운영 기준의 선택 항목 규칙과 견준다", "배포 전후의 동의 비율을 계산해 견준다"]', 30),
    ('JUDGE', '화면을 어떻게 고칠지 정했는가', NULL, '["선택 항목을 체크하지 않은 상태로 바꾼다", "고친 뒤 동의 비율이 돌아오는지 확인한다"]', 25),
    ('JUDGE', '이미 가입한 고객에 대한 조치를 적었는가', NULL, '["배포 뒤 가입자의 광고 수신 동의를 다시 확인받는다", "확인 전까지 광고 발송을 멈춘다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '행사 화면의 진행 표시와 할인 적용 점검',
    '■ 상황
직원 20명이 일하는 수공예 장터 사이트 운영 회사입니다. 여름 할인 행사가 화면에는 아직 진행 중이라고 나오는데 실제로는 할인이 적용되지 않는다는 고객 문의가 어제 저녁에 17건 들어왔습니다. 프론트엔드 담당자가 행사 화면의 마감 표시를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 행사 화면 마감 표시 코드
// event/countdown.js (2026-06-08 배포)
const EVENT_END = new Date(''2026-06-15T23:59:00+09:00'');

export function isOpen(now) {
  return now < EVENT_END;
}

■ 자료 2. 행사 운영 계획서
[여름 할인 행사 운영 계획]

- 행사 기간: 6월 8일 00:00부터 6월 14일 23:59까지
- 할인 적용은 서버에서 행사 기간에만 합니다.
- 마감 뒤에는 화면에 종료 안내를 띄웁니다.

■ 자료 3. 고객 문의 요약
[행사 관련 문의 요약, 6월 15일]

- 화면에 남은 시간이 표시되는데 결제 금액에 할인이 없음
- 문의가 들어온 시각: 6월 15일 오전 9시부터 오후 8시
- 문의 고객 가운데 6명은 결제를 마쳤음',
    '자료를 검토해 화면에는 행사 중으로 보이는데 할인이 적용되지 않은 원인을 정리하고, 화면을 어떻게 고칠지와 결제한 고객에 대한 조치를 적은 글을 작성하세요.',
    '- 화면의 마감 날짜가 운영 계획의 마감 날짜보다 하루 늦게 적혀 있습니다. (자료: "const EVENT_END = new Date(''2026-06-15T23:59:00+09:00'');")',
    '15 - 14 = 1',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '행사 화면의 진행 표시와 할인 적용 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '화면 코드에 적힌 행사 마감 날짜를 찾았는가', '2026-06-15', NULL, 25),
    ('JUDGE', '원인을 자료 근거로 설명했는가', NULL, '["화면 코드의 마감 날짜와 운영 계획의 마감 날짜를 나란히 인용한다", "서버는 계획대로 할인을 끝냈다는 점을 설명한다"]', 30),
    ('JUDGE', '화면을 어떻게 고칠지 정했는가', NULL, '["마감 날짜를 운영 계획과 같게 고친다", "날짜를 화면 코드에 따로 적지 않고 서버에서 받아 오는 방법을 제안한다"]', 25),
    ('JUDGE', '결제한 고객에 대한 조치를 적었는가', NULL, '["행사 중으로 보고 결제한 고객에게 할인분을 돌려주거나 선택권을 준다", "문의하지 않은 고객도 찾는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '그림 설명글 누락 점검 보고서 검증',
    '■ 상황
직원 36명이 일하는 지역 도서관 안내 사이트 운영 회사입니다. 화면을 소리로 읽어 주는 프로그램을 쓰는 이용자가 그림 내용을 알 수 없다는 민원을 넣었습니다. 담당자가 지난달 접근성 점검 보고서를 원본 점검표와 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 화면별 그림 점검표
[그림 설명글 점검표, 2026-05-20 점검]

화면 | 그림 수 | 설명글이 있는 그림 수
첫 화면 | 40 | 31
도서 검색 | 25 | 20
행사 안내 | 18 | 10

■ 자료 2. 5월 접근성 점검 보고서
[5월 접근성 점검 보고서 요약]

- 점검 대상: 첫 화면, 도서 검색, 행사 안내
- 설명글이 없는 그림: 12개
- 다음 달 안에 모두 고칠 예정

■ 자료 3. 접근성 운영 기준
[접근성 운영 기준]

- 내용을 전달하는 그림에는 모두 설명글을 넣습니다.
- 설명글이 없는 그림이 화면 하나에 5개를 넘으면 그 화면을 먼저 고칩니다.
- 점검 보고서에는 화면별 누락 개수를 적습니다.',
    '자료를 검토해 점검 보고서의 누락 개수가 점검표와 맞는지 확인하고, 어느 화면부터 고칠지 순서를 정한 글을 작성하세요.',
    '- 보고서의 누락 개수가 점검표로 계산한 개수보다 적습니다. (자료: "- 설명글이 없는 그림: 12개")
- 행사 안내 화면은 설명글이 없는 그림이 가장 많은 비율을 차지합니다. (자료: "행사 안내 | 18 | 10")',
    '40 - 31 = 9
25 - 20 = 5
18 - 10 = 8
9 + 5 + 8 = 22
22 != 12',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '그림 설명글 누락 점검 보고서 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '점검 보고서에 적힌 설명글이 없는 그림 개수를 찾았는가', '12', NULL, 25),
    ('JUDGE', '보고서의 누락 개수가 맞는지 계산으로 확인했는가', NULL, '["화면마다 그림 수에서 설명글이 있는 그림 수를 뺀다", "세 화면의 누락 개수를 더해 보고서의 값과 견준다"]', 30),
    ('JUDGE', '어느 화면부터 고칠지 순서를 정했는가', NULL, '["화면 하나에 누락이 5개를 넘는 화면을 기준에 따라 먼저 둔다", "순서를 정한 이유를 숫자로 적는다"]', 25),
    ('JUDGE', '보고서를 어떻게 고칠지 적었는가', NULL, '["화면별 누락 개수를 적는다는 기준을 지키게 한다", "민원인에게 안내할 일정을 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '후기 작성 화면 글자 수 제한 점검',
    '■ 상황
직원 23명이 일하는 캠핑 용품 대여 서비스 회사입니다. 후기를 길게 쓰면 중간에서 더 입력되지 않는다는 고객 문의가 이번 달에 14건 들어왔습니다. 프론트엔드 담당자가 후기 작성 화면의 입력 제한을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 후기 작성 화면 코드
<!-- review/write.html (2026-04-07 배포) -->
<form id="review-form">
  <textarea name="content" maxlength="200"
    placeholder="후기를 남겨 주세요"></textarea>
  <span class="counter">0 / 200</span>
  <button type="submit">등록</button>
</form>

■ 자료 2. 후기 운영 정책
[후기 운영 정책, 2026-03 개정]

- 후기는 500자까지 쓸 수 있습니다.
- 100자 이상 쓴 후기에는 적립금 300원을 줍니다.
- 사진은 3장까지 올릴 수 있습니다.

■ 자료 3. 후기 서버 검증 규칙
# review-api/validation.yml
content:
  min-length: 10
  max-length: 500
photos:
  max-count: 3',
    '자료를 검토해 후기가 중간에서 더 입력되지 않는 원인을 정리하고, 화면에서 고칠 내용과 확인 방법을 적은 글을 작성하세요.',
    '- 화면의 입력 제한이 정책과 서버의 제한보다 짧아 고객이 정해진 글자 수만큼 쓰지 못합니다. (자료: "<textarea name="content" maxlength="200"")',
    '200 != 500
200 < 500
500 - 200 = 300',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '후기 작성 화면 글자 수 제한 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '후기 작성 화면 코드에 적힌 최대 글자 수를 찾았는가', '200', NULL, 25),
    ('JUDGE', '입력되지 않는 원인을 자료 근거로 설명했는가', NULL, '["화면 코드의 제한과 정책의 글자 수를 나란히 인용한다", "서버 검증 규칙은 정책과 같다는 점을 확인한다"]', 30),
    ('JUDGE', '화면에서 고칠 내용을 정했는가', NULL, '["입력 제한을 정책 값으로 바꾼다", "글자 수 표시도 함께 바꾼다"]', 25),
    ('JUDGE', '확인 방법을 적었는가', NULL, '["정책의 최대 글자 수만큼 써서 등록되는지 확인한다", "문의가 줄었는지 볼 기간을 정한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '회원가입 화면 비밀번호 검증 기준 점검',
    '■ 상황
회원 12만 명이 쓰는 직원 30명 규모의 동네 운동 모임 앱 회사입니다. 이번 달 들어 가입 버튼을 눌러도 가입이 안 된다는 문의가 19건 들어왔습니다. 화면에서는 오류 문구 없이 처음 화면으로 돌아간다는 제보가 많아 프론트엔드 팀이 아래 자료를 모았습니다.

■ 자료 1. 가입 화면 검증 코드
// signup/validate.js (2026-03-11 배포)
const MIN_PASSWORD_LENGTH = 8;

export function validatePassword(value) {
  if (value.length < MIN_PASSWORD_LENGTH) {
    return ''비밀번호가 너무 짧습니다.'';
  }
  return null;
}

■ 자료 2. 가입 서버 거절 집계
[auth-api 가입 거절 집계, 2026-04-01 ~ 2026-04-14]

거절 사유 | 건수
email_duplicated | 388
password_too_short | 214
nickname_duplicated | 97

■ 자료 3. 계정 보안 정책 공지
[계정 보안 정책 변경 공지, 2026-03-25]

- 4월 1일부터 새 비밀번호는 10자 이상이어야 합니다.
- 서버는 4월 1일 0시부터 새 기준으로 가입 요청을 검사합니다.
- 화면 안내 문구와 검증 코드도 같은 날까지 바꿉니다.',
    '자료를 검토해 가입이 안 되는 원인을 정리하고, 화면에서 무엇을 고쳐야 하는지와 고친 뒤 확인할 방법을 보고서로 작성하세요.',
    '- 화면 검증 기준이 4월부터 바뀐 서버 기준보다 낮아 화면을 통과한 비밀번호가 서버에서 거절됩니다. (자료: "const MIN_PASSWORD_LENGTH = 8;")
- 화면 검증을 통과하고도 서버에서 길이 때문에 거절된 가입 요청이 2주 동안 이만큼 쌓였습니다. (자료: "password_too_short | 214")',
    '8 != 10
8 < 10
388 + 214 + 97 = 699',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '회원가입 화면 비밀번호 검증 기준 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '서버 거절 집계에서 비밀번호 길이 때문에 거절된 건수를 찾았는가', '214', NULL, 25),
    ('JUDGE', '가입이 안 되는 원인을 자료 근거로 설명했는가', NULL, '["화면 검증 코드의 최소 길이와 정책 공지의 기준을 나란히 인용한다", "서버가 거절한 건수를 근거로 든다"]', 30),
    ('JUDGE', '화면에서 고칠 내용을 정했는가', NULL, '["검증 코드의 최소 길이를 정책 기준에 맞춘다", "서버가 거절했을 때 사유를 화면에 보여 주자고 제안한다", "안내 문구도 함께 바꾼다"]', 25),
    ('JUDGE', '고친 뒤 확인할 방법을 적었는가', NULL, '["길이 때문에 거절된 건수가 줄었는지 다시 집계한다", "확인할 기간을 정한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '첫 화면 배너 이미지 용량 점검과 개선 제안',
    '■ 상황
직원 22명이 일하는 수제 간식 온라인 쇼핑몰 회사입니다. 지난달 첫 화면 배너를 네 장으로 늘린 뒤 휴대전화에서 첫 화면이 늦게 뜬다는 고객 문의가 2주 동안 26건 들어왔습니다. 프론트엔드 담당자가 배너 이미지 용량을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 첫 화면 배너 이미지 목록
[첫 화면 배너 이미지 목록, 디자인팀 전달]

파일 | 크기(KB) | 형식
banner-spring.png | 820 | PNG
banner-gift.png | 640 | PNG
banner-new.png | 910 | PNG
banner-review.jpg | 430 | JPG
합계 | 2,400 | -

■ 자료 2. 화면 성능 지침
[화면 성능 지침, 2026-02 정리]

- 첫 화면에서 내려받는 이미지 합계는 1,500KB 이하로 유지합니다.
- 사진은 JPG나 WEBP 형식으로 저장합니다.
- 화면 아래쪽 이미지는 보일 때 내려받도록 설정합니다.

■ 자료 3. 디자인팀 전달 메일
보낸 사람: 디자인팀 오세린
받는 사람: 프론트엔드 담당
제목: 봄 시즌 배너 4종 전달

봄 시즌 배너 4종을 전달합니다. 용량은 목록 표의 합계를 참고해 주세요.
지침보다 조금 넘지만 화질을 위해 PNG로 유지했으면 합니다.
배너는 네 장 모두 첫 화면 맨 위에서 차례로 넘어가게 해 주세요.',
    '자료를 검토해 첫 화면이 늦게 뜨는 원인을 정리하고, 디자인팀에 요청할 내용과 화면 쪽에서 고칠 내용을 구분해 보고서를 작성하세요.',
    '- 표의 합계 행이 네 파일의 크기를 더한 값보다 작게 적혀 있어 실제 용량은 더 큽니다. (자료: "합계 | 2,400 | -")',
    '820 + 640 + 910 + 430 = 2,800
2,800 != 2,400
2,800 > 1,500',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '첫 화면 배너 이미지 용량 점검과 개선 제안')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배너 이미지 목록 표의 합계 행에 적힌 크기를 찾았는가', '2,400', NULL, 25),
    ('JUDGE', '첫 화면이 늦게 뜨는 원인을 자료 근거로 설명했는가', NULL, '["네 파일의 크기를 직접 더해 실제 합계를 구한다", "실제 합계가 지침의 상한을 넘는다는 점을 보인다", "표의 합계 행이 실제 합계와 다름을 짚는다"]', 30),
    ('JUDGE', '디자인팀에 요청할 내용을 정했는가', NULL, '["사진 배너의 형식을 지침에 맞게 바꿔 달라고 요청한다", "목록 표의 합계를 다시 확인해 달라고 요청한다"]', 25),
    ('JUDGE', '화면 쪽에서 고칠 내용을 적었는가', NULL, '["처음 보이는 배너만 먼저 내려받는 방법을 제안한다", "고친 뒤 용량을 다시 확인할 방법을 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '상품 리뷰 이미지 업로드 실패 문의 증가 원인 분석',
    '■ 상황
직원 23명이 일하는 소규모 커머스 회사입니다. 지난주부터 상품 상세 페이지에서 구매자가 리뷰 사진을 올리지 못한다는 문의가 이틀 동안 14건 들어왔습니다. 개발팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 업로드 실패 로그
[2026-04-13 업로드 요청 로그]

13:02:41 POST /api/review/image file=beach.jpg size=7,340,032 result=rejected reason=size_limit
13:05:19 POST /api/review/image file=shoe.jpg size=4,128,760 result=rejected reason=size_limit
13:09:55 POST /api/review/image file=bag.png size=2,884,610 result=success
13:14:07 POST /api/review/image file=desk.jpg size=9,216,004 result=rejected reason=size_limit
13:21:33 POST /api/review/image file=ring.jpg size=5,760,884 result=rejected reason=size_limit

■ 자료 2. 업로드 설정 파일
# review-service/config/upload.yml
upload:
  max-file-size-bytes: 5242880
  allowed-extensions:
    - jpg
    - jpeg
    - png
  max-files-per-request: 3

■ 자료 3. 고객센터 문의 메일
보낸 사람: 고객센터 김유진
받는 사람: 개발팀
제목: 4월 2주 리뷰 이미지 업로드 실패 문의

안녕하세요, 개발팀입니다.
4월 2주 화요일과 수요일에 리뷰 사진 업로드 실패 문의가 14건 접수되었습니다.
구매자들은 카메라로 찍은 원본 사진을 올리면 실패한다고만 알려준다고 합니다.
같은 사진은 메신저로 보내면 용량이 크지 않냐는 문의도 있었습니다.
업로드 제한이 몇 인티인지 안내해 주시면 답변하겠습니다.

■ 자료 4. 개발팀 회의록
일시: 2026-04-15 10:00
참석: 개발팀 3명, 디자인팀 1명, 운영팀 1명

- 업로드 실패 문의가 이틀간 14건 접수되었습니다.
- 운영팀이 서버 로그를 확인해 보라고 했습니다.
- 디자인팀은 이미지 리사이즈 기능을 추가하자고 제안했습니다.
- 업로드 용량 기준을 다시 정한 뒤 안내 문구를 수정하기로 했습니다.',
    '자료를 검토해 업로드 실패 원인을 정리하고, 오늘 할 조치와 재발을 막는 방법을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 설정상 허용 용량이 약 5메가바이트라, 로그에서 거부된 파일들과 비교하면 기준을 알 수 있습니다. (자료: "max-file-size-bytes: 5242880")
- 거부된 파일들의 용량이 설정 기준보다 커서 실패했다는 근거가 됩니다. (자료: "13:02:41 POST /api/review/image file=beach.jpg size=7,340,032 result=rejected reason=size_limit")',
    '7,340,032 != 5,242,880
9,216,004 != 5,242,880
7,340,032 > 5,242,880
9,216,004 > 5,242,880
5,760,884 > 5,242,880
4,128,760 < 5,242,880',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '상품 리뷰 이미지 업로드 실패 문의 증가 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '업로드 설정에서 허용 용량을 확인해 그 값을 찾았는가', '5242880', NULL, 25),
    ('FIND', '로그에서 거부된 파일의 용량을 하나 골라 그 값을 찾았는가', '9,216,004', NULL, 15),
    ('JUDGE', '업로드 실패 원인을 자료 근거로 설명했는가', NULL, '["설정 파일의 허용 용량과 로그에 적힌 거부 사유를 함께 인용한다", "거부된 파일들의 용량이 기준보다 큼을 수치로 비교한다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["용량 기준을 사용자에게 안내하는 일을 먼저 제시한다", "서버에서 거부한 파일의 용량을 확인하는 방법을 적는다"]', 20),
    ('JUDGE', '재발을 막을 개선안을 제시했는가', NULL, '["업로드 전에 용량을 확인하거나 리사이즈하는 방법을 제안한다", "실패한 파일과 성공한 파일의 용량을 비교해 기준을 다시 정한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '중고거래 앱 검색 자동완성 응답 지연 원인 분석 보고서',
    '■ 상황
직원 32명이 일하는 중고거래 앱 회사입니다. 검색창에 글자를 입력할 때마다 자동완성 목록을 가져오는 요청이 몰려서, 지난주 서버 응답 시간이 평소보다 늦어졌다는 개발팀 문의가 들어왔습니다. 프론트엔드 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 자동완성 요청 로그
[2026-05-11 14:00 ~ 14:05, 게이트웨이 수집]

14:00:02.113 GET /api/search/suggest?q=에 214건
14:00:07.480 GET /api/search/suggest?q=에 198건
14:00:12.905 GET /api/search/suggest?q=자 233건
14:00:18.260 GET /api/search/suggest?q=자 205건
14:00:23.771 GET /api/search/suggest?q=전 241건
합계 1,091건

■ 자료 2. 자동완성 컴포넌트 코드
// src/components/SearchBox.tsx
const [keyword, setKeyword] = useState('''');
useEffect(() => {
  fetchSuggest(keyword);
}, [keyword]);

// api-client.ts
const DEBOUNCE_MS = 300;
export function fetchSuggest(word: string) {
  return api.get(''/api/search/suggest'', { params: { q: word } });
}

■ 자료 3. API 게이트웨이 메일
보낸 사람: 인프라팀 정하늘
받는 사람: 프론트엔드팀
제목: 5월 2주 자동완성 API 호출량 안내

안녕하세요, 인프라팀입니다.
5월 2주(5월 4일~10일) 자동완성 API 호출은 총 78,420건으로 집계되었습니다.
동일 기간 상품 목록 API 호출은 51,300건이었습니다.
자동완성 요청의 평균 응답 시간은 240ms, 상품 목록 API는 180ms입니다.
클라이언트 쪽 요청 간격 설정을 한 번 확인해 주세요.

■ 자료 4. 프론트엔드 팀 회의록
일시: 2026-05-12 10:00
참석: 프론트엔드팀 4명, 인프라팀 1명

- 자동완성 요청을 몇 밀리초 모아서 보내기로 하고, api-client.ts의 DEBOUNCE_MS 값을 500으로 올리자는 의견이 나왔습니다.
- 검색창에 한 글자 입력할 때마다 바로 요청을 보낸다는 점이 공통 원인으로 지적되었습니다.
- 응답 시간 기준은 인프라팀 집계를 그대로 쓰기로 했습니다.',
    '자료를 검토해 자동완성 요청이 몰리는 원인을 정리하고, 오늘 적용할 조치와 우선순위를 A4 1쪽 보고서로 제출하세요. 코드 수정 방향과 확인 방법도 함께 적어야 합니다.',
    '- 입력값이 바뀔 때마다 즉시 요청을 보내므로 대기 시간이 없는 상태가 원인입니다. (자료: "useEffect(() => {
  fetchSuggest(keyword);
}, [keyword]);")
- 코드에 정의된 대기 시간 값이 회의록에서 언급한 500과 달라 어느 값을 기준으로 삼을지 정해야 합니다. (자료: "const DEBOUNCE_MS = 300;")',
    '214 + 198 + 233 + 205 + 241 = 1,091
78,420 / 51,300 > 1
240 > 180',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '중고거래 앱 검색 자동완성 응답 지연 원인 분석 보고서')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '자동완성 컴포넌트 코드에서 대기 시간 값으로 설정된 숫자를 찾았는가', '300', NULL, 25),
    ('JUDGE', '요청이 몰리는 원인을 자료 근거로 설명했는가', NULL, '["입력값이 바뀔 때마다 즉시 요청을 보낸다는 점을 코드 근거로 든다", "로그의 분당 요청 건수와 게이트웨이 집계를 함께 인용한다"]', 30),
    ('JUDGE', '오늘 적용할 조치와 우선순위를 정했는가', NULL, '["요청을 모아서 보내는 코드 수정을 먼저 할 일로 제시한다", "대기 시간 값을 얼마로 둘지 수치와 함께 적는다"]', 25),
    ('JUDGE', '수정 후 확인할 방법을 제시했는가', NULL, '["호출량이 줄었는지 다시 집계해 확인하는 시점을 적는다", "응답 시간 기준을 인프라팀 집계와 비교한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '특정 브라우저에서 버튼 미표시 문의 급증 원인 분석',
    '■ 상황
직원 32명이 일하는 커머스 프론트엔드 팀입니다. 사내 디자인 시스템 라이브러리를 모든 화면에서 함께 쓰고 있습니다. 지난주부터 일부 고객에게서 결제 버튼과 장바구니 버튼이 아예 보이지 않는다는 문의가 사흘 동안 18건 들어왔습니다. 디자인팀과 프론트엔드 팀이 함께 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 고객 문의 접수 기록
[6월 1주 고객 문의 접수, 고객지원팀 집계]

접수 시각 | 채널 | 브라우저 | 내용
2026-06-01 09:14:22 | 전화 | 사파리 15.4 | 결제 버튼이 안 보임
2026-06-01 13:47:05 | 메일 | 사파리 15.4 | 장바구니 버튼이 화면에 없음
2026-06-02 10:31:48 | 채팅 | 사파리 15.4 | 상품 페이지에서 담기 버튼이 사라짐
2026-06-02 18:05:33 | 전화 | 사파리 15.4 | 결제 버튼이 안 보임
2026-06-03 11:22:19 | 메일 | 사파리 15.4 | 장바구니 버튼이 없음
합계: 18건

■ 자료 2. 컴포넌트 라이브러리 설치 로그
$ npm install @shop/ui@2.4.1
added 1 package in 2s

$ npm ls @shop/ui
@shop/ui@2.4.1

# package.json
{
  "dependencies": {
    "@shop/ui": "^2.3.0"
  }
}

# 빌드 산출물 파일 수
src/components: 42 files
dist/assets: 37 files

■ 자료 3. 브라우저 오류 콘솔 캡처
[사파리 15.4 개발자 도구, 2026-06-03 11:25]

Uncaught SyntaxError: Unexpected token ''?''. (assets/button-3f2a.js, line 18)
CSS custom property ''--ui-button-radius'' is not supported
[warn] fallback applied: border-radius 0px

■ 자료 4. 디자인팀 메일
보낸 사람: 디자인팀 정수연
받는 사람: 프론트엔드팀
제목: 컴포넌트 라이브러리 지원 범위 안내

안녕하세요, 디자인팀입니다.
6월 1일부터 라이브러리 지원 범위를 사파리 15.4까지로 정하고 안내 문구를 수정했습니다.
버전 관리는 프론트엔드팀에서 진행해 주시면 됩니다.
지원 브라우저 목록은 라이브러리 저장소의 문서에 적힌 대로 유지해 주세요.',
    '자료를 검토해 버튼이 사라지는 문제를 원인별로 정리하고, 오늘 적용할 조치와 확인 방법, 버전을 정하는 기준을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 설치된 버전은 2.4.1인데 선언 범위는 2.3.0이라 팀마다 다른 버전이 설치될 수 있습니다. (자료: ""@shop/ui": "^2.3.0"")
- 원본 파일 수와 빌드 산출물 수가 달라 일부 컴포넌트가 배포에서 빠졌을 가능성을 보여줍니다. (자료: "src/components: 42 files")',
    '42 - 37 = 5
18 != 0',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '특정 브라우저에서 버튼 미표시 문의 급증 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '라이브러리 설치 로그에서 확인되는 버전을 찾았는가', '2.4.1', NULL, 20),
    ('FIND', '빌드 산출물 파일 수를 자료에서 찾았는가', '37', NULL, 20),
    ('JUDGE', '버튼이 사라지는 원인을 자료 근거로 설명했는가', NULL, '["설치된 버전과 선언 범위가 다름을 지적한다", "원본 파일 수와 산출물 파일 수가 다름을 근거로 든다", "오류 콘솔의 문구를 인용해 스타일 적용 실패를 설명한다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["버전 고정 또는 선언 범위 수정을 먼저 할 일로 제시한다", "디자인팀과 버전을 함께 정하는 기준을 적는다"]', 20),
    ('JUDGE', '확인 방법을 제시했는가', NULL, '["지원 브라우저에서 실제로 버튼을 확인하는 절차를 적는다", "산출물 파일 수를 다시 세어 확인하는 시점을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '정적 자산 캐시 만료 실패로 늘어난 흰 화면 문의 분석',
    '■ 상황
직원 32명이 일하는 커머스 회사로, 웹 프론트엔드와 모바일 웹 화면을 함께 만듭니다. 지난주 금요일 저녁부터 상품 목록 페이지를 열면 화면이 완전히 깨지는 문의가 들어왔습니다. 담당 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 에러 로그
[2026-07-08 19:42:11] ERROR chunk-load failed type=ChunkLoadError file=product-list.[hash].js
[2026-07-08 19:42:15] ERROR chunk-load failed type=ChunkLoadError file=product-list.[hash].js
[2026-07-08 19:43:02] INFO user agent=Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) Safari/605.1.15
[2026-07-08 19:43:11] WARN retry attempt=2 result=failed

■ 자료 2. 배포 로그
[deploy 2026-07-08] build start: 19:10:05
[deploy 2026-07-08] asset copy done: 19:12:33
[deploy 2026-07-08] cache-control set to public, max-age=3600
[deploy 2026-07-08] deploy complete: 19:13:20

■ 자료 3. 고객 문의 접수 기록
접수 1건: "상품 목록을 눌렀더니 화면이 그냥 흰색입니다" (07-08 19:45, iOS 사파리 버전 17.5)
접수 2건: " newly 올라온 상품이 안 보입니다" (07-08 20:12, 안드로이드 크롬)
접수 3건: "새로고침 하니까 되네요" (07-08 20:31, iOS 사파리)',
    '자료를 검토해 화면이 깨지는 원인을 정리하고, 오늘 할 조치와 재발을 막는 방법을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 정적 자산 캐시 만료 기간을 1시간으로 setting해 두어, 배포 이후에도 오래된 파일이 브라우저에 남을 수 있음을 보여줍니다. (자료: "cache-control set to public, max-age=3600")',
    '3600 / 60 = 60',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '정적 자산 캐시 만료 실패로 늘어난 흰 화면 문의 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '에러가 난 파일 종류를 찾았는가', '3600', NULL, 35),
    ('JUDGE', '원인을 자료 근거로 설명했는가', NULL, '["캐시 만료 기간을 근거로 든다", "오래된 파일이 남아 있다는 점을 설명한다"]', 35),
    ('JUDGE', '조치와 우선순위를 정했는가', NULL, '["즉시 적용할 방법과 이후 계획을 함께 적는다", "확인 시점을 적는다"]', 30)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 프론트엔드 / 중급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '검색 입력창의 과도한 서버 요청 원인 조사',
    '■ 상황
하루 방문 9만 회 규모의 직원 39명 규모의 중고 서적 거래 사이트 회사입니다. 검색 서버의 요청 수가 지난달의 여섯 배로 늘어 서버 비용 경고가 왔습니다. 방문 수는 그대로여서 프론트엔드 팀이 검색 입력창의 동작을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 검색 입력창 코드
// search/SearchBox.jsx (2026-05-27 배포)
function onChange(e) {
  setKeyword(e.target.value);
  // 입력할 때마다 추천 검색어 요청
  fetchSuggestions(e.target.value);
}
// DEBOUNCE_MS = 300 설정은 화면 개편 때 빠짐

■ 자료 2. 검색 서버 요청 집계
[추천 검색어 요청 집계]

기간 | 하루 검색 이용 횟수 | 하루 추천 검색어 요청 수
5월 3주 | 40,000 | 60,000
6월 1주 | 40,000 | 360,000

■ 자료 3. 검색 화면 설계 문서
[검색 입력창 설계]

- 입력이 300밀리초 동안 멈추면 추천 검색어를 요청합니다.
- 두 글자 이상일 때만 요청합니다.
- 검색 한 번에 추천 검색어 요청은 평균 2번을 넘지 않게 합니다.

■ 자료 4. 검색어 길이 집계
[6월 1주 검색어 길이]

- 평균 검색어 길이: 9자
- 한 글자 검색어 비율: 4%',
    '자료를 검토해 추천 검색어 요청이 늘어난 원인을 코드와 집계의 숫자로 설명하고, 코드를 어떻게 고칠지와 확인 방법을 보고서로 작성하세요.',
    '- 글자를 입력할 때마다 바로 요청을 보내 검색 한 번에 글자 수만큼 요청이 나갑니다. (자료: "fetchSuggestions(e.target.value);")
- 검색 이용 횟수는 그대로인데 요청 수만 여섯 배가 되었습니다. (자료: "6월 1주 | 40,000 | 360,000")',
    '360,000 / 40,000 = 9
60,000 / 40,000 = 1.5
360,000 / 60,000 = 6
9 > 2',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '검색 입력창의 과도한 서버 요청 원인 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '요청 집계에서 6월 1주의 하루 추천 검색어 요청 수를 찾았는가', '360,000', NULL, 25),
    ('JUDGE', '요청이 늘어난 원인을 숫자로 설명했는가', NULL, '["검색 한 번에 나가는 요청 수를 배포 전후로 계산한다", "배포 뒤의 값이 평균 검색어 길이와 같다는 점을 연결한다", "입력이 멈출 때까지 기다리는 처리가 빠진 코드를 든다"]', 35),
    ('JUDGE', '설계와 견주었는가', NULL, '["검색 한 번에 평균 2번을 넘지 않는다는 설계 기준과 견준다", "두 글자 이상일 때만 요청한다는 조건도 빠졌는지 짚는다"]', 20),
    ('JUDGE', '코드를 어떻게 고칠지와 확인 방법을 적었는가', NULL, '["입력이 멈춘 뒤 요청하는 처리를 되살린다", "고친 뒤 검색 한 번에 나가는 요청 수를 다시 잰다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '상품 화면 가격과 결제 금액의 차이 조사',
    '■ 상황
해외 상품을 원화로 바꿔 파는 직원 42명 규모의 직구 쇼핑몰 회사입니다. 상품 화면의 가격과 결제 화면의 금액이 몇 원씩 다르다는 고객 문의가 이번 달에 46건 들어왔습니다. 프론트엔드 팀이 가격 계산 코드를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 상품 화면 가격 계산 코드
// product/price.js
export function toWon(usd, rate) {
  // 상품 화면: 한 개 가격을 먼저 원 단위로 올림
  return Math.ceil(usd * rate);
}
export function lineTotal(usd, rate, qty) {
  return toWon(usd, rate) * qty;
}

■ 자료 2. 결제 서버 금액 계산 규칙
[결제 금액 계산 규칙]

- 달러 가격에 수량을 곱한 뒤 환율을 곱합니다.
- 마지막에 한 번만 원 단위 아래를 버립니다.
- 고객에게는 결제 서버의 금액을 청구합니다.

■ 자료 3. 문의 사례
[가격 문의 사례, 환율 1,385.5 적용]

달러 가격 | 수량 | 상품 화면 금액 | 결제 금액
12.99 | 3 | 53,994 | 53,992
7.49 | 5 | 51,890 | 51,886

■ 자료 4. 가격 표시 운영 기준
[가격 표시 운영 기준]

- 화면에 보이는 금액과 청구 금액은 같아야 합니다.
- 금액 계산은 한 곳의 규칙을 따릅니다.
- 차이가 생기면 청구 금액을 기준으로 화면을 고칩니다.',
    '자료를 검토해 상품 화면의 금액과 결제 금액이 다른 원인을 계산 방식의 차이로 설명하고, 화면 코드를 어떻게 고칠지 보고서로 작성하세요.',
    '- 상품 화면은 한 개 가격을 먼저 올림한 뒤 수량을 곱해 결제 서버의 계산 순서와 다릅니다. (자료: "return Math.ceil(usd * rate);")
- 같은 상품과 수량인데 두 화면의 금액이 2원 다릅니다. (자료: "12.99 | 3 | 53,994 | 53,992")',
    '53,994 - 53,992 = 2
51,890 - 51,886 = 4
53,994 != 53,992',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '상품 화면 가격과 결제 금액의 차이 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '문의 사례에서 첫 번째 주문의 상품 화면 금액을 찾았는가', '53,994', NULL, 15),
    ('FIND', '문의 사례에서 첫 번째 주문의 결제 금액을 찾았는가', '53,992', NULL, 15),
    ('JUDGE', '금액이 다른 원인을 계산 방식으로 설명했는가', NULL, '["상품 화면은 한 개 가격을 먼저 올림한다는 코드를 든다", "결제 서버는 수량을 곱한 뒤 마지막에 버린다는 규칙을 든다", "올림과 버림, 계산 순서의 두 가지 차이를 모두 짚는다"]', 30),
    ('JUDGE', '사례의 숫자로 차이를 확인했는가', NULL, '["사례마다 두 금액의 차이를 계산한다", "수량이 많을수록 차이가 커질 수 있다는 점을 적는다"]', 20),
    ('JUDGE', '화면 코드를 어떻게 고칠지 제안했는가', NULL, '["결제 서버와 같은 순서와 방식으로 계산하게 고친다", "금액을 서버에서 받아 보여 주는 방법을 견준다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '장바구니가 하루 만에 비워지는 문제 조사',
    '■ 상황
회원 18만 명인 직원 40명 규모의 유기농 식품 쇼핑몰 회사입니다. 담아 둔 상품이 다음 날이면 사라진다는 고객 문의가 이번 달에 27건 들어왔습니다. 장바구니는 고객 기기에 저장하는 방식이라 프론트엔드 팀이 저장 코드를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 장바구니 저장 코드
// cart/storage.js (2026-05-12 배포)
const EXPIRE_HOURS = 24;

export function saveCart(items) {
  const expiresAt = Date.now() + EXPIRE_HOURS * 3600 * 1000;
  localStorage.setItem(''cart'', JSON.stringify({ items, expiresAt }));
}

■ 자료 2. 장바구니 운영 정책
[장바구니 운영 정책]

- 담은 상품은 7일 동안 보관합니다.
- 보관 기간이 끝나기 하루 전에 알림을 보냅니다.
- 품절된 상품은 장바구니에 남기고 품절 표시를 합니다.

■ 자료 3. 5월 배포 변경 메모
[2026-05-12 변경 메모]

- 장바구니 저장 코드를 새로 작성했습니다.
- 보관 기간은 시험할 때 쓰던 값을 그대로 두었습니다.
- 알림 기능은 다음 배포에 넣기로 했습니다.

■ 자료 4. 장바구니 이용 집계
[장바구니 이용 집계]

기간 | 장바구니에 담은 뒤 이틀 넘어 주문한 건수
4월 3주 | 1,860
5월 3주 | 95',
    '자료를 검토해 장바구니가 하루 만에 비워지는 원인을 정리하고, 코드를 어떻게 고칠지와 이 문제가 주문에 준 영향을 보고서로 작성하세요.',
    '- 보관 시간이 정책의 7일이 아니라 하루로 설정되어 있습니다. (자료: "const EXPIRE_HOURS = 24;")
- 배포 뒤로 담은 지 이틀이 넘어 주문하는 건수가 크게 줄었습니다. (자료: "5월 3주 | 95")',
    '7 * 24 = 168
24 != 168
1,860 - 95 = 1,765',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '장바구니가 하루 만에 비워지는 문제 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '이용 집계에서 배포 뒤 주간의 이틀 넘어 주문한 건수를 찾았는가', '95', NULL, 15),
    ('FIND', '이용 집계에서 배포 전 주간의 이틀 넘어 주문한 건수를 찾았는가', '1,860', NULL, 15),
    ('JUDGE', '장바구니가 비워지는 원인을 자료 근거로 설명했는가', NULL, '["코드의 보관 시간과 정책의 보관 기간을 같은 단위로 바꿔 견준다", "시험 값을 그대로 두었다는 변경 메모를 든다"]', 20),
    ('JUDGE', '코드를 어떻게 고칠지 정했는가', NULL, '["보관 시간을 정책에 맞는 값으로 계산해 제시한다", "이미 저장된 장바구니는 어떻게 되는지 적는다"]', 20),
    ('JUDGE', '주문에 준 영향을 숫자로 보였는가', NULL, '["배포 전후의 이틀 넘어 주문한 건수를 견준다", "줄어든 건수를 계산한다"]', 15),
    ('JUDGE', '남은 작업을 짚었는가', NULL, '["보관 기간이 끝나기 전 알림이 아직 없다는 점을 적는다", "고친 뒤 확인할 지표를 정한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '외국어 화면 문구 누락 현황 점검',
    '■ 상황
한국어, 영어, 일본어로 서비스하는 직원 47명 규모의 한옥 숙소 예약 사이트 회사입니다. 일본어 화면 곳곳에 문구 대신 영문 부호가 그대로 보인다는 고객 문의가 이번 달에 21건 들어왔습니다. 프론트엔드 팀이 언어별 문구 파일을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 언어별 문구 파일 집계
[locales 폴더 문구 개수, 2026-06-09 빌드]

언어 | 문구 개수
한국어(ko.json) | 1,240
영어(en.json) | 1,180
일본어(ja.json) | 1,105

■ 자료 2. 번역 진행 보고
[6월 1주 번역 진행 보고, 번역 담당]

- 5월에 추가된 예약 변경 화면의 문구 60개는 한국어만 작성했습니다.
- 영어와 일본어 번역 완료율: 100%
- 완료율은 번역을 맡긴 문구 가운데 받은 문구의 비율입니다.

■ 자료 3. 문구 표시 코드
// i18n/translate.js
export function t(key, lang) {
  const table = tables[lang];
  // 문구가 없으면 부호를 그대로 돌려줌
  return table[key] ?? key;
}

■ 자료 4. 다국어 운영 기준
[다국어 운영 기준]

- 세 언어의 문구 개수는 배포 때 같아야 합니다.
- 번역이 없는 문구는 영어 문구로 대신 보여 줍니다.
- 문구 개수가 다르면 배포를 막습니다.',
    '자료를 검토해 일본어 화면에 부호가 그대로 보이는 원인을 정리하고, 빠진 문구의 규모와 배포 절차에서 고칠 점을 보고서로 작성하세요.',
    '- 일본어 문구가 한국어보다 135개 적어 그만큼의 자리에 부호가 그대로 보입니다. (자료: "일본어(ja.json) | 1,105")
- 문구가 없을 때 영어 문구로 대신하지 않고 부호를 그대로 보여 줘 운영 기준과 다르게 동작합니다. (자료: "return table[key] ?? key;")
- 완료율은 맡긴 문구만 센 값이라 맡기지 않은 문구의 누락이 드러나지 않습니다. (자료: "- 영어와 일본어 번역 완료율: 100%")',
    '1,240 - 1,105 = 135
1,240 - 1,180 = 60
1,105 != 1,240',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '외국어 화면 문구 누락 현황 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '문구 파일 집계에서 일본어 문구 개수를 찾았는가', '1,105', NULL, 25),
    ('JUDGE', '부호가 그대로 보이는 원인을 자료 근거로 설명했는가', NULL, '["언어별 문구 개수를 견줘 일본어에서 빠진 개수를 계산한다", "문구가 없으면 부호를 돌려주는 코드를 든다", "운영 기준의 대신 보여 주기 규칙과 코드가 다름을 짚는다"]', 35),
    ('JUDGE', '번역 진행 보고의 한계를 짚었는가', NULL, '["완료율이 맡긴 문구만 센 값이라는 점을 든다", "영어에서도 빠진 문구가 있다는 점을 계산으로 보인다"]', 20),
    ('JUDGE', '배포 절차에서 고칠 점을 제안했는가', NULL, '["문구 개수가 다르면 배포를 막는 검사를 넣는다", "새 화면의 문구를 번역에 맡기는 절차를 둔다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '목록 마지막 쪽이 보이지 않는 문제 조사',
    '■ 상황
공연 1,200여 건의 예매를 중개하는 직원 38명 규모의 공연 예매 서비스 회사입니다. 공연 목록 맨 끝에 등록한 공연이 화면에서 보이지 않는다는 기획사 문의가 이번 주에 5건 들어왔습니다. 프론트엔드 팀이 목록 화면의 쪽 나누기 처리를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 목록 화면 쪽 나누기 코드
// list/pagination.js (2026-06-01 배포)
const PAGE_SIZE = 20;

export function lastPage(total) {
  return Math.floor(total / PAGE_SIZE);
}

■ 자료 2. 공연 목록 응답 기록
[GET /api/shows 응답 요약, 2026-06-10 11:20]

total: 1,284
pageSize: 20
page: 1
items: 20건

■ 자료 3. 품질 점검 기록
[6월 2주 품질 점검 기록, QA 담당 정리]

- 목록 화면 아래쪽 쪽 번호는 64까지 표시됨
- 64쪽에는 공연 20건이 보임
- 주소에 쪽 번호 65를 직접 넣으면 공연이 더 보임
- 기획사가 6월 9일에 등록한 공연은 목록에서 찾지 못함

■ 자료 4. 기획사 문의 메일
보낸 사람: 달빛기획 운영 담당
받는 사람: 고객지원팀
제목: 새로 등록한 공연이 목록에 없습니다

6월 9일에 공연을 등록했고 관리 화면에는 정상으로 나옵니다.
그런데 고객이 보는 목록에서는 끝까지 넘겨도 보이지 않습니다.
검색으로는 찾을 수 있습니다. 확인 부탁드립니다.',
    '자료를 검토해 일부 공연이 목록에서 보이지 않는 원인을 계산으로 설명하고, 고칠 방법과 확인 방법을 보고서로 작성하세요.',
    '- 전체 건수를 쪽 크기로 나눈 뒤 소수점을 버려 나머지 공연이 들어갈 마지막 쪽이 계산에서 빠집니다. (자료: "return Math.floor(total / PAGE_SIZE);")
- 서버에는 65쪽이 있는데 화면이 쪽 번호를 64까지만 만든다는 뜻입니다. (자료: "- 주소에 쪽 번호 65를 직접 넣으면 공연이 더 보임")',
    '1,284 / 20 = 64.2
64 * 20 = 1,280
1,284 - 1,280 = 4
64 != 65',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '목록 마지막 쪽이 보이지 않는 문제 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '목록 응답 기록에서 전체 공연 건수를 찾았는가', '1,284', NULL, 20),
    ('JUDGE', '공연이 보이지 않는 원인을 계산으로 설명했는가', NULL, '["전체 건수를 쪽 크기로 나눈 값을 구한다", "소수점을 버리는 코드 때문에 마지막 쪽이 빠진다는 점을 설명한다", "보이지 않는 공연이 몇 건인지 계산한다"]', 25),
    ('JUDGE', '자료의 다른 근거로 설명을 뒷받침했는가', NULL, '["쪽 번호를 직접 넣으면 공연이 더 보인다는 점검 기록을 든다", "검색으로는 찾을 수 있다는 기획사 메일을 든다"]', 20),
    ('JUDGE', '고칠 방법을 제안했는가', NULL, '["나머지가 있으면 쪽을 하나 더 만들도록 계산을 고친다", "전체 건수가 쪽 크기로 나누어떨어지는 경우도 함께 확인한다"]', 20),
    ('JUDGE', '확인 방법을 적었는가', NULL, '["마지막 쪽에 남은 공연이 보이는지 확인한다", "문의한 기획사의 공연으로 다시 확인한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '빌드 결과물 용량 증가 원인 분석과 감량 계획',
    '■ 상황
월 방문자 80만 명인 직원 45명 규모의 중고 카메라 거래 서비스 회사입니다. 지난 배포 뒤 상품 목록 화면이 뜨는 시간이 1초 가까이 늘었다는 내부 측정 결과가 나왔습니다. 프론트엔드 팀은 빌드 결과물 용량이 늘어난 것으로 보고 아래 자료를 모았습니다.

■ 자료 1. 빌드 결과 보고서
[build report 2026-05-20, 압축 후 크기]

파일 | 크기(KB)
main.js | 312
vendor.js | 468
chart.js | 196
총합 | 876

■ 자료 2. 용량 예산 문서
[화면 용량 예산, 프론트엔드 팀 합의]

- 첫 화면에서 내려받는 스크립트 총합은 900KB 이하로 유지합니다.
- 총합이 예산을 넘으면 배포 전에 팀장 승인을 받습니다.
- 한 화면에서만 쓰는 기능은 따로 나누어 필요할 때 내려받습니다.

■ 자료 3. 5월 배포 변경 내역
[2026-05-20 배포 변경 내역]

- 판매자 통계 화면에 그래프 기능 추가
- 그래프 라이브러리를 공통 묶음에 포함
- 빌드 보고서 총합이 예산 안이라 승인 절차는 생략

■ 자료 4. 화면 사용 기록 요약
[5월 3주 화면별 방문 수]

화면 | 방문 수
상품 목록 | 412,000
상품 상세 | 268,000
판매자 통계 | 9,400',
    '자료를 검토해 상품 목록 화면이 느려진 원인을 정리하고, 용량을 줄일 방법과 배포 절차에서 고칠 점을 담은 보고서를 작성하세요.',
    '- 보고서의 총합이 세 파일 크기를 더한 값보다 100KB 작게 적혀 있어 예산 안으로 보였습니다. (자료: "총합 | 876")
- 방문이 적은 판매자 통계 화면에서만 쓰는 기능이 모든 화면에서 내려받는 묶음에 들어갔습니다. (자료: "- 그래프 라이브러리를 공통 묶음에 포함")',
    '312 + 468 + 196 = 976
976 != 876
976 > 900
976 - 900 = 76',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '빌드 결과물 용량 증가 원인 분석과 감량 계획')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '빌드 보고서의 총합 행에 적힌 크기를 찾았는가', '876', NULL, 15),
    ('FIND', '그래프 기능 파일의 크기를 찾았는가', '196', NULL, 15),
    ('JUDGE', '상품 목록 화면이 느려진 원인을 자료 근거로 설명했는가', NULL, '["세 파일의 크기를 직접 더해 실제 총합을 구한다", "실제 총합이 예산을 넘는다는 점을 보인다", "그래프 기능이 공통 묶음에 들어간 변경 내역을 든다"]', 30),
    ('JUDGE', '용량을 줄일 방법을 제안했는가', NULL, '["그래프 기능을 판매자 통계 화면에서만 내려받게 나누자고 제안한다", "나눈 뒤 첫 화면 총합이 얼마가 되는지 계산한다", "방문 수 기록을 근거로 든다"]', 25),
    ('JUDGE', '배포 절차에서 고칠 점을 짚었는가', NULL, '["보고서 총합만 믿고 승인 절차를 생략한 점을 적는다", "총합을 자동으로 검사하는 방법을 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '매장 재고 조회 화면 스크롤 버벅임 원인 분석 보고서',
    '■ 상황
직원 28명이 일하는 사내 커머스 운영팀에서 매장 재고 조회 화면을 관리합니다. 이 화면은 전국 128개 매장의 재고 행을 한 번에 그리는데, 점장님들로부터 스크롤이 끊긴다는 문의가 이번 달 19건 들어왔습니다. 운영팀은 원인을 찾기 위해 성능 측정 자료를 모았습니다.

■ 자료 1. 성능 측정 보고서
[재고 조회 화면 성능 측정, 2026-03-10 운영팀 작성]

측정 기기: 사내 개발용 노트북 (사양 동일 5대)

항목 | 값
매장 수 | 128
행 높이(설계 기준) | 32px
스크롤 응답 시간 | 620ms
평균 프레임 | 34fps
목표 응답 시간 | 300ms

측정 방법: 재고 목록 화면을 열고 맨 위에서 맨 아래까지 스크롤하는 동작을 5회 반복해 평균값을 기록했습니다.

■ 자료 2. 재고 목록 화면 구현 코드
// src/views/stock/StockList.vue
const ROW_HEIGHT = 48;
const BUFFER_ROWS = 5;

function visibleRange(scrollTop, viewportHeight) {
  const start = Math.floor(scrollTop / ROW_HEIGHT) - BUFFER_ROWS;
  const end = Math.ceil((scrollTop + viewportHeight) / ROW_HEIGHT) + BUFFER_ROWS;
  return { start, end };
}

// 한 번에 그리는 행 수 = (전체 높이 - 화면 밖 행) / ROW_HEIGHT

■ 자료 3. 화면 설계 기준 문서
[재고 조회 화면 설계 기준, 2025-08-12 확정]

행 높이: 32px
화면 밖 미리 그리기 행 수: 10행
스크롤 응답 목표: 300ms 이내

화면 설계 시 전체 목록 높이는 매장 수에 행 높이를 곱해 계산하도록 규정했습니다.

■ 자료 4. 운영팀 메일
보낸 사람: 점장 김세호
받는 사람: 커머스 운영팀
제목: 재고 화면 스크롤이 끊긴다는 문의

안녕하세요, 운영팀입니다.
오늘 오전 10시 20분에 재고 조회 화면을 열었습니다.
매장을 3개씩 비교하려고 아래로 스크롤하면 화면이 1초 넘게 멈춥니다.
같은 시간대 다른 점장님들께도 같은 문의가 4건 더 들어왔습니다.
화면 높이를 줄이면 나아지는지 확인 부탁드립니다.',
    '자료를 검토해 재고 조회 화면의 스크롤 지연 원인을 정리하고, 오늘 적용할 조치와 이후 개선 계획을 우선순위를 정해 보고서 형태로 제출하세요.',
    '- 설계 기준 문서의 행 높이 32px와 코드에 적힌 값이 달라 목록 전체 높이가 다르게 계산됩니다. (자료: "const ROW_HEIGHT = 48;")
- 설계 문서가 정한 미리 그리기 10행보다 절반만 그려져 스크롤 때 빈 영역이 생깁니다. (자료: "const BUFFER_ROWS = 5;")',
    '48 != 32
5 != 10
620 > 300',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '매장 재고 조회 화면 스크롤 버벅임 원인 분석 보고서')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '성능 측정 보고서에서 스크롤 응답 시간을 찾았는가', '620', NULL, 20),
    ('FIND', '화면 구현 코드에서 행 높이에 쓰는 값을 찾았는가', '48', NULL, 25),
    ('JUDGE', '스크롤 지연의 원인을 자료 근거로 설명했는가', NULL, '["코드에 적힌 행 높이와 설계 문서의 행 높이가 다름을 지적한다", "미리 그리는 행 수를 코드 값과 문서 기준으로 나란히 비교한다", "응답 시간과 목표 시간을 함께 인용해 초과는 수치로 보여 준다"]', 20),
    ('JUDGE', '오늘 적용할 조치와 우선순위를 정했는가', NULL, '["행 높이 값을 어느 쪽 기준으로 맞출지 결정하고 근거를 적는다", "화면 높이를 줄이는 임시 조치와 본수정을 구분해 제시한다"]', 20),
    ('JUDGE', '이후 개선 계획과 확인 방법을 적었는가', NULL, '["고친 뒤 응답 시간을 다시 측정할 시점과 기기를 적는다", "점장 문의가 들어온 다른 매장 화면에도 같은 값이 쓰였는지 확인할 방법을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '다국어 리소스 누락으로 특정 언어 화면이 깨지는 원인 분석',
    '■ 상황
직원 32명이 일하는 이커머스 솔루션 회사로, 자사 쇼핑 앱 프론트엔드를 개발해 고객사에 납품합니다. 지난달 정체 언어 지원 확대 작업 후 일본어와 영어 화면에서 일부 문구가 그대로 노출되는 문의가 들어왔습니다. 고객사 지원팀이 지난 2주간 접수한 화면 오류 문의는 총 63건이며, 이 중 언어 전환과 관련된 문의가 상당하다고 합니다. 개발팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 로케일별 리소스 키 집계 표
[3월 1주 기준, 프론트엔드팀 작성]

로케일 | 키 개수 | 파일 크기(kb)
ko | 1,284 | 96.4
en | 1,263 | 88.1
ja | 1,190 | 74.6
zh | 1,205 | 79.3
합계 | 4,942 | 338.4

■ 자료 2. 빌드 산출물 리포트
[build-report.txt, 2026-03-09 18:22 실행]

locale bundle summary
ko: 1,284 keys / 96.4 kb
en: 1,263 keys / 88.1 kb
ja: 1,190 keys / 74.6 kb
zh: 1,205 keys / 79.3 kb
merged total keys: 4,842
missing key warnings: 12

■ 자료 3. QA 테스트 기록
[QA-3417, 2026-03-08, 담당: 박*라]

언어 전환 시나리오 테스트
1. ko 기본 화면: 문구 정상 노출
2. en 전환: 3개 문구가 영어 그대로 노출 (기다, 취소)
3. ja 전환: 12개 문구가 영어 그대로 노출
4. zh 전환: 문구 정상 노출

결측 건수 합계: 38

■ 자료 4. 개발 메일
보낸 사람: 김*현 (프론트엔드팀)
받는 사람: 정*민 (고객사 지원팀)
제목: 3월 언어별 리소스 상태 공유

정*민님, 요청하신 언어별 키 현황 정리해서 보냅니다.
ko 1,284개, en 1,263개, ja 1,190개, zh 1,205개입니다.
ja가 가장 적습니다. 다음 주에 ja 리소스를 보강할 예정입니다.',
    '자료를 검토해 언어 전환 시 문구가 노출되지 않는 원인을 자료에 적힌 수치로 설명하고, 고객사에 보낼 답변과 개발팀의 조치 계획을 우선순위를 정해 보고서로 제출하세요.',
    '- 빌드 리포트의 병합 키 총수가 표의 로케일별 합계와 달라, 어느 한쪽이 실제 리소스와 다음을 보여줍니다. (자료: "merged total keys: 4,842")
- QA 기록의 결측 건수 합계가 언어별 노출 문구 수를 더한 값과 달라, 실제 누락 규모를 확인해야 합니다. (자료: "결측 건수 합계: 38")',
    '1,284 + 1,263 + 1,190 + 1,205 = 4,942
3 + 12 != 38
4,942 != 4,842',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '다국어 리소스 누락으로 특정 언어 화면이 깨지는 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '빌드 산출물 리포트에 적힌 병합 키 총수를 찾았는가', '4,842', NULL, 20),
    ('FIND', 'QA 기록에 적힌 결측 건수 합계를 찾았는가', '38', NULL, 20),
    ('JUDGE', '언어 전환 시 문구가 노출되지 않는 원인을 자료 수치로 설명했는가', NULL, '["언어별 키 개수와 병합 키 총수를 함께 인용한다", "누락된 키가 어느 언어에 몰려 있는지 자료에서 찾는다"]', 25),
    ('JUDGE', '고객사에 보낼 답변과 개발팀의 조치 계획을 구분해 제시했는가', NULL, '["고객사에는 즉시 사용 가능한 문구와 안내 시점을 적는다", "리소스 보강 작업의 순서를 결정하고 근거를 든다"]', 20),
    ('JUDGE', '재발 방지와 확인 계획을 제시했는가', NULL, '["빌드 단계에서 키 누락을 검사하는 방법을 제안한다", "수정 후 다시 확인할 시점이나 담당을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '사내 물류 시스템 배송 조회 화면의 흰 화면 오류 원인 분석',
    '■ 상황
직원 32명이 일하는 물류 소프트웨어 회사입니다. 사내 배송 조회 화면에서 상태 필터를 적용하면 화면이 한 번 하얗게 깜빡인 뒤 데이터가 0건으로 표시되는 문의가 이번 달에 12건 들어왔습니다. 개발팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 브라우저별 오류 집계 표
[3월 배송 조회 화면 오류 신고 집계, QA팀 작성]

브라우저 | 오류 건수 | 평균 로딩 시간(초)
크롬 | 21 | 3.2
사파리 | 18 | 5.7
엣지 | 8 | 4.1
합계 | 52 | -

■ 자료 2. QA 테스트 메일
보낸 사람: QA팀 정하늘
받는 사람: 개발팀
제목: 3월 배송 조회 화면 오류 신고 정리

안녕하세요, QA팀입니다.
3월 한 달 동안 배송 조회 화면에서 필터 적용 시 데이터가 0건으로 표시된 신고는 총 47건이었습니다.
사파리에서 가장 많았고, 크롬 다음이었습니다.
상세 재현 절차는 아래에 적습니다.

■ 자료 3. 빌드 설정 파일
# webpack.config.js (3월 배포본)
const path = require(''path'');

module.exports = {
  entry: ''./src/index.js'',
  output: {
    filename: ''[name].bundle.js'',
    chunkFilename: ''chunk.[id].js''
  },
  optimization: {
    splitChunks: {
      maxSize: 0,
      cacheGroups: {
        vendors: { test: /[\\/]node_modules[\\/]/, chunks: ''all'' }
      }
    }
  },
  performance: {
    maxAssetSize: 250000,
    hints: false
  }
};

■ 자료 4. 배포 회의록
일시: 2026-04-03 14:00
참석: 개발팀 3명, QA팀 1명

- 3월 배포본에서 청크를 나누지 않고 하나의 파일로 묶어 나갔습니다.
- 성능 지표는 평균 4.3초로 집계되었습니다.
- 다음 주까지 필터 로직을 수정하겠다고 언급했습니다.',
    '자료를 검토해 흰 화면 오류의 원인을 정리하고, 오늘 할 조치와 재발을 막는 방법을 우선순위와 함께 보고서로 제출하세요.',
    '- 표의 각 행 합계는 47인데 합계 행에는 52라고 적혀 있어 표 안의 숫자가 서로 맞지 않습니다. (자료: "사파리 | 18 | 5.7")
- QA 메일의 47건과 표 합계 행의 52건이 달라 어느 쪽을 믿을지 정해야 합니다. (자료: "3월 한 달 동안 배송 조회 화면에서 필터 적용 시 데이터가 0건으로 표시된 신고는 총 47건이었습니다.")',
    '21 + 18 + 8 = 47
52 != 47',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '사내 물류 시스템 배송 조회 화면의 흰 화면 오류 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '표에서 사파리의 오류 건수를 찾았는가', '18', NULL, 25),
    ('JUDGE', '오류 원인을 자료 근거로 설명했는가', NULL, '["표의 각 행 합과 합계 행이 다름을 지적한다", "QA 메일의 건수와 표의 숫자를 함께 인용한다", "빌드 설정 파일을 근거로 청크 분할 상태를 설명한다"]', 30),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["필터 로직 수정을 먼저 할 일로 제시한다", "번들 크기를 줄이는 방법을 함께 적는다"]', 25),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["수정 뒤 다시 확인할 시점을 적는다", "누구에게 확인받을지 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '상품 상세 페이지 이미지 전환안과 로딩 지표 분석',
    '■ 상황
직원 32명이 일하는 커머스 회사에서 상품 상세 페이지의 이미지 로딩이 느리다는 고객 문의가 이번 달 41건 들어왔습니다. 프론트엔드 팀은 이미지 포맷과 캐시 설정을 바꿔 첫 화면 로딩을 줄이려고 합니다. 대표가 다음 주 회의에서 쓸 개선안을 요청해서 팀이 아래 자료를 모았습니다.

■ 자료 1. 디바이스별 성능 측정 결과
[성능 측정, 2026-04-13 10:00~10:40, 내부 측정 도구 출력]

디바이스 | 이미지 요청 수 | LCP(초) | 총 transferred(KB)
데스크톱 Chrome | 68 | 2.4 | 1,840
모바일 Safari | 74 | 3.9 | 2,120
모바일 Chrome | 74 | 3.6 | 2,050
합계 | 216 | - | 6,010

측정 대상: 상품 상세 페이지 상위 노출 상품 20개

■ 자료 2. 빌드 산출물 리포트
[빌드 산출물, main 브랜치 2026-04-12 빌드]

chunk | size(KB) | gzip(KB)
product-detail | 412 | 138
common | 265 | 97
image-adapter | 48 | 19
합계 | 725 | 254

이미지 포맷 지원: webp, jpeg, png

■ 자료 3. 인수팀 메일
보낸 사람: 이미지 운영팀 정하늘
받는 사람: 프론트엔드팀
제목: 상품 이미지 원본 포맷 안내

안녕하세요, 이미지 운영팀입니다.
상품 이미지는 등록 단계에서 webp로 변환되어 저장됩니다.
원본은 jpeg와 png만 받으며, avif는 아직 받지 않습니다.
변환 작업은 업로드 시점에 한 번만 실행되고 저장 용량은 평균 38% 줄어듭니다.

■ 자료 4. 정기 회의록
일시: 2026-04-13 15:00
참석: 프론트엔드팀 4명, 이미지 운영팀 1명

- 모바일 Safari에서 LCP가 가장 나쁘다는 의견이 나왔습니다.
- 이미지 요청 수를 절반으로 줄이는 안을 먼저 검토하기로 했습니다.
- 원본 포맷을 avif로 넓히면 변환 용량이 더 줄지 확인해 보자는 말이 나왔습니다.
- 다음 측정는 4월 27일에 다시 하기로 했습니다.',
    '자료를 검토해 상품 상세 페이지의 이미지 로딩이 느린 원인을 정리하고, 포맷과 캐시 개선안을 우선순위를 정해 다음 주 회의용 A4 1쪽 보고서로 제출하세요.',
    '- 표의 합계 행 숫자가 각 디바이스 수치를 더한 값과 달라 다시 확인해야 할 지점을 보여줍니다. (자료: "합계 | 216 | - | 6,010")
- 변환 파이프라인이 받는 포맷이 메일 안내와 빌드 리포트의 지원 목록과 달라 개선안 범위를 정할 때 필요합니다. (자료: "원본은 jpeg와 png만 받으며, avif는 아직 받지 않습니다.")',
    '68 + 74 + 74 = 216
1,840 + 2,120 + 2,050 = 6,010
412 + 265 + 48 = 725',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '상품 상세 페이지 이미지 전환안과 로딩 지표 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '성능 측정 표에서 다시 확인해야 하는 이미지 요청 수 합계를 찾았는가', '216', NULL, 25),
    ('JUDGE', '로딩이 느린 원인을 자료 근거로 설명했는가', NULL, '["디바이스별 LCP와 총 전송량을 함께 인용한다", "모바일 Safari의 수치가 가장 나쁨을 짚는다", "합계 행과 각 디바이스 수치의 관계를 확인해 표를 다시 읽는다"]', 30),
    ('JUDGE', '포맷과 캐시 개선안을 구체적으로 제시했는가', NULL, '["이미지 운영팀이 받는 포맷 범위를 근거로 개선안을 정한다", "요청 수를 줄이는 방법을 이미지 단위로 적는다", "번들 크기와 전송량 중 무엇을 먼저 줄일지 판단을 밝힌다"]', 25),
    ('JUDGE', '개선 효과를 확인할 방법을 계획에 넣었는가', NULL, '["다음 측정 시점을 회의록의 일정에 맞춰 적는다", "같은 상품 20개로 다시 측정한다고 조건을 밝힌다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 프론트엔드 / 고급 (6개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '자동 로그인 유지 기능의 저장 방식 보안 검토',
    '■ 상황
회원 95만 명인 직원 88명 규모의 병원 예약 앱 회사입니다. 외부 보안 점검에서 웹 화면의 로그인 정보 저장 방식이 위험하다는 지적을 받았고, 같은 주에 다른 사람이 내 예약을 봤다는 고객 신고도 3건 들어왔습니다. 프론트엔드 팀이 로그인 유지 코드를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 로그인 유지 코드
// auth/session.js (2026-04-22 배포)
export function saveLogin(token) {
  // 자동 로그인: 브라우저를 닫아도 유지
  localStorage.setItem(''access_token'', token);
}
// 토큰 유효 시간: 서버 설정 720시간

■ 자료 2. 화면 보안 설계 문서
[웹 로그인 보안 설계]

- 로그인 정보는 화면 코드가 읽을 수 없는 쿠키에 담습니다.
- 접근 토큰의 유효 시간은 1시간으로 하고 갱신 토큰으로 다시 받습니다.
- 공용 컴퓨터 선택 시 브라우저를 닫으면 로그아웃합니다.

■ 자료 3. 외부 보안 점검 결과 요약
[외부 보안 점검 요약, 2026-06-09]

- 후기 작성란에 넣은 코드가 다른 고객의 화면에서 실행됨
- 실행된 코드가 저장된 접근 토큰을 읽을 수 있음
- 위험도: 높음

■ 자료 4. 4월 22일 변경 메모
[변경 메모]

- 자동 로그인이 자주 풀린다는 문의를 줄이려고 저장 방식을 바꿨습니다.
- 토큰 유효 시간을 1시간에서 720시간으로 늘렸습니다.
- 보안 검토는 다음 분기로 미뤘습니다.

■ 자료 5. 의심 접속 집계
[6월 1주 ~ 2주 의심 접속]

항목 | 값
한 토큰이 서로 다른 나라에서 쓰인 건수 | 214
이 가운데 예약 내역을 조회한 건수 | 187',
    '자료를 검토해 로그인 정보가 새어 나갈 수 있는 경로를 설계와 견주어 설명하고, 피해 범위와 지금 할 조치, 저장 방식의 개선안을 기술 보고서로 작성하세요.',
    '- 접근 토큰을 화면 코드가 읽을 수 있는 곳에 저장해 설계와 다릅니다. (자료: "localStorage.setItem(''access_token'', token);")
- 후기에 넣은 코드가 다른 고객의 토큰을 읽어 갈 수 있는 경로가 열려 있습니다. (자료: "- 실행된 코드가 저장된 접근 토큰을 읽을 수 있음")
- 토큰이 새어 나가면 한 달 동안 쓸 수 있습니다. (자료: "- 토큰 유효 시간을 1시간에서 720시간으로 늘렸습니다.")',
    '720 / 24 = 30
720 > 1
214 - 187 = 27',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '자동 로그인 유지 기능의 저장 방식 보안 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '의심 접속 집계에서 한 토큰이 여러 나라에서 쓰인 건수를 찾았는가', '214', NULL, 15),
    ('FIND', '의심 접속 집계에서 그 가운데 예약 내역을 조회한 건수를 찾았는가', '187', NULL, 10),
    ('JUDGE', '새어 나갈 수 있는 경로를 설계와 견주어 설명했는가', NULL, '["토큰 저장 위치를 설계의 쿠키 방식과 견준다", "후기 작성란의 코드 실행과 토큰 읽기가 이어지는 경로를 설명한다", "유효 시간이 늘어난 점이 피해를 키운다는 점을 계산과 함께 적는다"]', 25),
    ('JUDGE', '피해 범위를 숫자로 밝혔는가', NULL, '["의심 접속 건수와 예약 내역 조회 건수를 든다", "고객 신고와 연결해 실제 피해 가능성을 판단한다"]', 15),
    ('JUDGE', '지금 할 조치를 정했는가', NULL, '["발급된 토큰을 모두 무효로 만든다", "후기 작성란의 코드 실행을 막는다", "예약 내역이 조회된 고객에게 알린다"]', 20),
    ('JUDGE', '저장 방식의 개선안을 냈는가', NULL, '["설계대로 화면 코드가 읽을 수 없는 쿠키와 짧은 유효 시간으로 되돌린다", "자동 로그인이 풀린다는 문의를 줄일 다른 방법을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '새 결제 화면 실험 결과 검증',
    '■ 상황
월 결제 18만 건 규모의 직원 79명 규모의 온라인 강의 플랫폼 회사입니다. 새 결제 화면이 결제 완료율을 크게 높였다는 실험 결과가 나와 전면 적용을 앞두고 있습니다. 프론트엔드 팀이 실험 화면의 기록 코드를 살펴보다 이상한 점을 발견해 아래 자료를 모았습니다.

■ 자료 1. 실험 결과 보고
[결제 화면 실험 결과, 2026-06-01 ~ 2026-06-14]

집단 | 결제 화면 진입 수 | 결제 완료 기록 수 | 완료율
기존 화면 | 30,000 | 12,000 | 40%
새 화면 | 30,000 | 16,800 | 56%
결론: 새 화면을 전면 적용합니다.

■ 자료 2. 새 화면의 완료 기록 코드
// checkout-v2/Complete.jsx
useEffect(() => {
  // 완료 화면이 그려질 때마다 기록
  track(''purchase_complete'', { orderId });
});
// 의존 값 목록이 없어 화면이 다시 그려질 때마다 실행됨

■ 자료 3. 결제 서버 주문 집계
[결제 서버 주문 집계, 같은 기간]

집단 | 결제가 완료된 주문 수
기존 화면 | 12,000
새 화면 | 12,300

■ 자료 4. 실험 분석 기준
[실험 분석 기준]

- 결제 완료는 주문 번호 기준으로 한 번만 셉니다.
- 화면 기록과 서버 집계가 2% 넘게 다르면 서버 집계를 씁니다.
- 완료율 차이가 3%포인트에 못 미치면 효과가 없는 것으로 봅니다.

■ 자료 5. 완료 기록 중복 점검
[새 화면 완료 기록 점검]

- 완료 기록 16,800건의 고유 주문 번호 수: 12,300
- 주문 하나에 기록이 여러 번 남은 주문 수: 3,900',
    '자료를 검토해 실험 결과의 완료율이 분석 기준에 맞게 집계되었는지 확인하고, 바로잡은 결과와 전면 적용에 대한 판단을 기술 보고서로 작성하세요.',
    '- 새 화면의 완료 기록 수가 결제 서버의 완료 주문 수보다 4,500건 많습니다. (자료: "새 화면 | 30,000 | 16,800 | 56%")
- 완료 화면이 다시 그려질 때마다 기록이 남아 한 주문이 여러 번 세어졌습니다. (자료: "// 의존 값 목록이 없어 화면이 다시 그려질 때마다 실행됨")
- 주문 번호로 한 번씩만 세면 서버 집계와 같습니다. (자료: "- 완료 기록 16,800건의 고유 주문 번호 수: 12,300")',
    '16,800 - 12,300 = 4,500
12,300 / 30,000 = 41%
12,000 / 30,000 = 40%
16,800 / 30,000 = 56%
4,500 / 12,300 > 2%',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '새 결제 화면 실험 결과 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '결제 서버 집계에서 새 화면의 결제가 완료된 주문 수를 찾았는가', '12,300', NULL, 20),
    ('JUDGE', '완료율이 기준에 맞게 집계되었는지 확인했는가', NULL, '["새 화면의 완료 기록 수와 서버의 완료 주문 수를 견줘 차이를 계산한다", "차이가 기준의 허용 범위를 넘는다는 점을 보인다", "기록이 중복된 원인을 코드로 설명한다"]', 25),
    ('JUDGE', '바로잡은 결과를 계산했는가', NULL, '["서버 집계로 새 화면의 완료율을 다시 계산한다", "기존 화면과의 완료율 차이를 구한다"]', 20),
    ('JUDGE', '전면 적용에 대한 판단을 냈는가', NULL, '["바로잡은 차이가 효과를 인정하는 기준에 못 미친다는 점을 보인다", "전면 적용을 보류하자는 판단과 이유를 적는다"]', 20),
    ('JUDGE', '재발 방지 방법을 제안했는가', NULL, '["완료 기록을 주문 번호 기준으로 한 번만 남기게 고친다", "실험 결과를 서버 집계와 대조하는 단계를 둔다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '구형 브라우저 화면 오류와 지원 범위 재검토',
    '■ 상황
월 방문 150,000회 규모의 직원 83명 규모의 온라인 보험 비교 서비스 회사입니다. 지난 배포 뒤 견적 화면이 하얗게만 보인다는 문의가 2주 동안 66건 들어왔고, 문의한 고객 대부분이 오래된 아이폰을 쓰고 있었습니다. 프론트엔드 팀이 브라우저별 오류를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 브라우저별 방문과 오류 집계
[6월 1주 ~ 2주 견적 화면 집계]

브라우저 | 방문 수 | 화면 오류가 난 방문 수
크롬 최신 | 84,000 | 420
사파리 16 이상 | 39,000 | 195
사파리 15 이하 | 12,000 | 4,800
그 밖 | 15,000 | 150

■ 자료 2. 빌드 대상 설정
# web/build.config (2026-05-30 수정)
targets:
  - chrome >= 110
  - safari >= 16
polyfills: none
minify: true

■ 자료 3. 브라우저 지원 정책
[브라우저 지원 정책]

- 방문 비중이 5% 이상인 브라우저는 지원 대상입니다.
- 지원 대상 브라우저의 화면 오류 비율은 1% 이하로 유지합니다.
- 지원 대상을 줄일 때는 방문 비중을 먼저 확인합니다.

■ 자료 4. 5월 30일 변경 메모
[변경 메모]

- 빌드 결과물 용량을 줄이려고 사파리 15 지원을 뺐습니다.
- 사파리 15 이하 방문은 거의 없다고 판단했습니다.
- 방문 비중은 따로 확인하지 않았습니다.

■ 자료 5. 견적 완료 집계
[견적 완료 집계]

기간 | 사파리 15 이하 견적 완료 건수
5월 3주 ~ 4주 | 1,440
6월 1주 ~ 2주 | 310',
    '자료를 검토해 견적 화면 오류의 원인과 영향을 받은 방문 규모를 계산으로 설명하고, 지원 범위를 어떻게 정할지와 재발 방지 절차를 기술 보고서로 작성하세요.',
    '- 사파리 15 이하에서만 방문 열 번 중 네 번꼴로 화면 오류가 났습니다. (자료: "사파리 15 이하 | 12,000 | 4,800")
- 빌드 대상에서 사파리 15가 빠져 그 브라우저에서 코드가 동작하지 않습니다. (자료: "- safari >= 16")
- 실제 방문 비중은 정책의 지원 기준을 넘는데 확인하지 않고 지원을 뺐습니다. (자료: "- 사파리 15 이하 방문은 거의 없다고 판단했습니다.")',
    '84,000 + 39,000 + 12,000 + 15,000 = 150,000
12,000 / 150,000 = 8%
12,000 / 150,000 > 5%
4,800 / 12,000 = 40%
1,440 - 310 = 1,130',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '구형 브라우저 화면 오류와 지원 범위 재검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '집계에서 사파리 15 이하의 화면 오류가 난 방문 수를 찾았는가', '4,800', NULL, 15),
    ('FIND', '견적 완료 집계에서 배포 뒤 사파리 15 이하의 견적 완료 건수를 찾았는가', '310', NULL, 15),
    ('JUDGE', '오류의 원인을 자료 근거로 설명했는가', NULL, '["브라우저별 오류 비율을 계산해 사파리 15 이하만 높다는 점을 보인다", "빌드 대상 설정에서 그 브라우저가 빠진 점을 든다"]', 20),
    ('JUDGE', '영향을 받은 규모를 계산했는가', NULL, '["사파리 15 이하의 방문 비중을 계산한다", "그 비중이 정책의 지원 기준을 넘는다는 점을 보인다", "배포 전후 견적 완료 건수의 차이를 계산한다"]', 25),
    ('JUDGE', '지원 범위를 어떻게 정할지 판단했는가', NULL, '["정책에 따라 사파리 15 이하를 다시 지원 대상에 넣는다", "용량을 줄이려던 목적과 어떻게 절충할지 적는다"]', 15),
    ('JUDGE', '재발 방지 절차를 제안했는가', NULL, '["지원 대상을 줄이기 전에 방문 비중을 확인하는 절차를 지키게 한다", "브라우저별 오류 비율을 배포 뒤에 살피는 장치를 둔다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '예매 당일 이중 결제 문의와 결제 화면 점검',
    '■ 상황
하루 주문 3,000건 규모의 직원 76명 규모의 공연 관람권 예매 회사입니다. 인기 공연 예매가 열린 지난 금요일, 결제가 두 번 되었다는 문의가 하루에 41건 들어왔습니다. 프론트엔드 팀이 결제 화면의 단추 처리를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 결제 화면 단추 코드
// checkout/pay-button.js (2026-06-02 배포)
button.addEventListener(''click'', async () => {
  showSpinner();
  await requestPayment(orderId);
  hideSpinner();
});
// 요청 중 단추를 막는 처리는 화면 개편 때 빠짐

■ 자료 2. 결제 요청 집계
[2026-06-12 결제 요청 집계]

항목 | 값
결제 요청 수 | 3,260
주문 번호 기준 고유 주문 수 | 3,100
결제 응답 평균 시간(초) | 6.5

■ 자료 3. 고객지원팀 환불 보고
[2026-06-15 이중 결제 환불 보고]

- 이중 결제 건수: 60건
- 문의가 들어온 건을 모두 환불했습니다.
- 추가 환불 대상은 없는 것으로 봅니다.

■ 자료 4. 결제 화면 설계 문서
[결제 화면 설계]

- 결제 요청을 보내는 동안 단추를 누를 수 없게 합니다.
- 같은 주문 번호의 요청이 다시 오면 서버가 처음 결과를 돌려줍니다.
- 결제 응답은 3초 안에 오는 것을 가정합니다.

■ 자료 5. 결제 서버 중복 처리 설정
# payment-api/idempotency.yml
enabled: false
key: order-id
ttl-seconds: 600',
    '자료를 검토해 이중 결제가 생긴 원인과 실제 규모를 숫자로 설명하고, 환불 보고를 어떻게 바로잡을지와 화면과 서버에서 고칠 점을 기술 보고서로 작성하세요.',
    '- 요청을 보내는 동안 단추를 다시 누를 수 있어 같은 주문의 결제 요청이 여러 번 나갔습니다. (자료: "// 요청 중 단추를 막는 처리는 화면 개편 때 빠짐")
- 서버의 중복 요청 처리도 꺼져 있어 화면에서 막지 못한 요청이 그대로 결제되었습니다. (자료: "enabled: false")
- 환불 보고는 문의가 들어온 건만 세어 요청 집계로 계산한 건수보다 적습니다. (자료: "- 이중 결제 건수: 60건")',
    '3,260 - 3,100 = 160
160 != 60
160 - 60 = 100
6.5 > 3',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '예매 당일 이중 결제 문의와 결제 화면 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '결제 요청 집계에서 하루 결제 요청 수를 찾았는가', '3,260', NULL, 15),
    ('FIND', '환불 보고에 적힌 이중 결제 건수를 찾았는가', '60', NULL, 10),
    ('JUDGE', '이중 결제의 실제 규모를 숫자로 설명했는가', NULL, '["결제 요청 수에서 고유 주문 수를 빼 중복 요청 건수를 구한다", "환불 보고의 건수와 다름을 짚는다", "아직 환불되지 않았을 수 있는 건수를 계산한다"]', 25),
    ('JUDGE', '이중 결제가 생긴 원인을 화면과 서버 양쪽에서 짚었는가', NULL, '["요청 중 단추를 막는 처리가 빠진 코드를 든다", "서버의 중복 요청 처리 설정이 꺼져 있다는 점을 든다", "응답 시간이 설계의 가정보다 길었다는 점을 든다"]', 20),
    ('JUDGE', '환불 보고를 어떻게 바로잡을지 정했는가', NULL, '["문의가 없던 중복 결제도 찾아 환불 대상에 넣는다", "해당 고객에게 먼저 알린다"]', 15),
    ('JUDGE', '화면과 서버에서 고칠 점을 제안했는가', NULL, '["단추를 막는 처리를 되살린다", "서버의 중복 요청 처리를 켠다", "고친 뒤 요청 수와 고유 주문 수를 다시 대조한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '검색 목록 화면의 과도한 서버 호출 원인 분석',
    '■ 상황
등록 매물 50만 건을 다루는 직원 110명 규모의 부동산 정보 서비스 회사입니다. 지난주부터 매물 목록 화면이 간헐적으로 비어 보인다는 문의가 나흘 동안 42건 들어왔고, 같은 기간 목록 서버의 호출 제한 경고도 늘었습니다. 프론트엔드 팀이 호출 양을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 목록 서버 호출 집계
[listing-api 호출 집계, 2026-06-15 하루]

항목 | 값
목록 화면 방문 수 | 4,200
목록 호출 수 | 58,800
분당 최대 호출 수 | 940
제한에 걸려 거절된 호출 수 | 3,150

■ 자료 2. 목록 화면 스크롤 처리 코드
// listing/scroll.js (2026-06-08 배포)
window.addEventListener(''scroll'', () => {
  if (nearBottom()) {
    loadNextPage();
  }
});

// 이전 버전에 있던 지연 처리와 중복 요청 차단은 화면 개편 때 빠짐

■ 자료 3. 목록 화면 설계 문서
[매물 목록 화면 설계, 2025-12]

- 한 번 방문에 목록 호출은 평균 5회로 예상합니다.
- 다음 쪽을 불러오는 동안에는 같은 요청을 다시 보내지 않습니다.
- 서버가 요청을 거절하면 잠시 뒤 다시 시도하고 빈 화면을 보여 주지 않습니다.

■ 자료 4. 목록 서버 호출 제한 정책
[listing-api 호출 제한 정책]

- 서비스 전체 호출은 분당 600회까지 허용합니다.
- 제한을 넘은 호출은 거절 응답을 돌려줍니다.
- 제한을 올리려면 서버 증설 검토가 필요합니다.

■ 자료 5. 서버팀 요청 메일
보낸 사람: 서버팀 강도현
받는 사람: 프론트엔드 팀
제목: 목록 호출 제한 상향 검토 요청 건

화면 쪽에서 제한을 분당 1,000회로 올려 달라는 요청을 받았습니다.
방문 수는 지난달과 비슷한데 호출만 늘어난 이유를 먼저 알려 주세요.
원인을 확인하기 전에는 증설을 진행하기 어렵습니다.',
    '자료를 검토해 목록 화면이 비어 보이는 원인을 호출 수 계산으로 설명하고, 제한 상향 요청에 어떻게 답할지와 화면에서 고칠 점을 담은 기술 보고서를 작성하세요.',
    '- 방문 한 번에 목록 호출이 설계 예상의 세 배 가까이 나가고 있습니다. (자료: "목록 호출 수 | 58,800")
- 스크롤할 때마다 같은 요청이 여러 번 나가는 원인이 개편 때 빠진 처리입니다. (자료: "// 이전 버전에 있던 지연 처리와 중복 요청 차단은 화면 개편 때 빠짐")
- 분당 호출이 허용 한도를 넘어 일부 호출이 거절되고 그때 화면이 비어 보입니다. (자료: "분당 최대 호출 수 | 940")',
    '58,800 / 4,200 = 14
14 > 5
940 > 600
4,200 * 5 = 21,000
58,800 - 21,000 = 37,800',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '검색 목록 화면의 과도한 서버 호출 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '호출 집계에서 하루 목록 호출 수를 찾았는가', '58,800', NULL, 15),
    ('FIND', '호출 집계에서 분당 최대 호출 수를 찾았는가', '940', NULL, 15),
    ('JUDGE', '화면이 비어 보이는 원인을 호출 수 계산으로 설명했는가', NULL, '["방문 한 번의 평균 호출 수를 계산한다", "그 값을 설계 문서의 예상과 견준다", "분당 최대 호출이 제한 정책의 한도를 넘는다는 점을 보인다"]', 25),
    ('JUDGE', '호출이 늘어난 기술 원인을 짚었는가', NULL, '["스크롤 처리 코드에서 지연 처리와 중복 요청 차단이 빠진 점을 든다", "거절 응답을 받았을 때 빈 화면이 되는 동작을 설계 문서와 견준다"]', 15),
    ('JUDGE', '제한 상향 요청에 어떻게 답할지 정했는가', NULL, '["방문 수가 그대로인데 호출만 늘었다는 점을 답에 담는다", "화면을 고치면 설계 예상대로 호출이 얼마로 줄어드는지 계산한다", "증설보다 화면 수정이 먼저라는 판단을 적는다"]', 20),
    ('JUDGE', '화면에서 고칠 점과 확인 방법을 적었는가', NULL, '["중복 요청 차단을 되살린다", "고친 뒤 방문당 호출 수를 다시 집계한다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '휴대전화 첫 화면 표시 속도 저하 분석 보고',
    '■ 상황
월 방문 100,000회 규모의 숙소 예약 사이트를 운영하는 직원 85명 규모의 여행 회사입니다. 지난달 화면 개편 뒤 휴대전화 예약 전환이 떨어졌다는 사업팀 보고가 있었습니다. 프론트엔드 팀은 실제 방문자의 화면 표시 속도를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 실사용자 속도 측정 집계
[5월 첫 화면 표시 속도 집계, 실사용자 측정]

기기 | 방문 수 | 느린 방문 수
휴대전화 | 62,000 | 21,700
데스크톱 | 31,000 | 3,100
태블릿 | 7,000 | 1,400
합계 | 100,000 | 26,200

느린 방문: 첫 화면의 가장 큰 그림이 4초 넘어 표시된 방문

■ 자료 2. 성능 목표 문서
[화면 성능 목표, 2026년]

- 느린 방문 비율은 전체 방문의 25% 이하로 유지합니다.
- 휴대전화의 느린 방문 비율은 30% 이하로 유지합니다.
- 목표를 넘으면 다음 배포에서 성능 개선을 먼저 다룹니다.

■ 자료 3. 개편 배포 설정
# web/next.config (2026-05-02 배포 발췌)
images:
  lazy-loading: false
  formats: [png, jpeg]
  device-sizes: [1920]
fonts:
  preload: true
  files: 6

■ 자료 4. 사업팀 주간 회의록
일시: 2026-06-03 11:00
참석: 사업팀 3명, 프론트엔드 2명

- 5월 느린 방문 비율은 18%로 목표 안이라고 보고했습니다.
- 휴대전화 예약 전환은 4월보다 낮아졌습니다.
- 성능 개선은 목표 안이므로 다음 분기로 미루기로 했습니다.

■ 자료 5. 화면 개편 변경 내역
[2026-05-02 화면 개편 변경 내역]

- 첫 화면 맨 위에 숙소 사진 큰 그림을 추가
- 그림은 기기와 상관없이 가로 1920 크기 한 가지로 제공
- 화면 아래 그림도 처음에 모두 내려받도록 변경',
    '자료를 검토해 휴대전화 전환이 떨어진 배경을 속도 수치로 설명하고, 회의 결정을 다시 볼 필요가 있는지와 개선 우선순위를 담은 기술 보고서를 작성하세요.',
    '- 회의에 보고된 비율이 측정 집계로 계산한 값보다 낮아 목표를 넘은 사실이 가려졌습니다. (자료: "- 5월 느린 방문 비율은 18%로 목표 안이라고 보고했습니다.")
- 휴대전화만 보면 느린 방문이 3분의 1을 넘어 휴대전화 목표도 넘었습니다. (자료: "휴대전화 | 62,000 | 21,700")
- 휴대전화에도 가로 1920 크기 그림을 그대로 내려보내 표시가 늦어집니다. (자료: "device-sizes: [1920]")',
    '21,700 + 3,100 + 1,400 = 26,200
26,200 / 100,000 > 25%
26,200 / 100,000 != 18%
21,700 / 62,000 > 30%',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '프론트엔드'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '휴대전화 첫 화면 표시 속도 저하 분석 보고')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '측정 집계에서 휴대전화의 느린 방문 수를 찾았는가', '21,700', NULL, 15),
    ('FIND', '회의록에 보고된 5월 느린 방문 비율 값을 찾았는가', '18', NULL, 15),
    ('JUDGE', '속도 수치로 현재 상태를 설명했는가', NULL, '["합계 행으로 전체 느린 방문 비율을 계산한다", "휴대전화의 느린 방문 비율을 따로 계산한다", "두 비율을 성능 목표와 견준다"]', 25),
    ('JUDGE', '회의 결정을 다시 볼 필요가 있는지 판단했는가', NULL, '["회의록의 비율과 계산한 비율이 다름을 짚는다", "목표를 넘으면 다음 배포에서 먼저 다룬다는 문서 내용을 근거로 든다"]', 15),
    ('JUDGE', '속도 저하의 기술 원인을 짚었는가', NULL, '["기기와 상관없이 큰 그림 한 가지만 제공하는 설정을 든다", "화면 아래 그림까지 처음에 내려받는 설정을 든다"]', 15),
    ('JUDGE', '개선 우선순위를 정했는가', NULL, '["휴대전화용 작은 그림 제공을 앞 순위에 둔다", "개선 뒤 다시 측정할 지표와 시점을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 데이터 / 초급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '이용 만족도 조사 결과 요약의 수치 확인',
    '■ 상황
직원 27명이 일하는 공유 오피스 운영 회사입니다. 분기마다 입주사를 대상으로 만족도 조사를 하고 결과를 건물주에게 보고합니다. 이번 분기 요약 보고의 수치가 높게 나와 데이터 담당자가 원본 응답과 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 만족도 조사 원본 집계
[2분기 만족도 조사 원본 집계]

응답 | 응답 수
매우 만족 | 48
만족 | 72
보통 | 50
불만족 | 22
매우 불만족 | 8

■ 자료 2. 만족도 조사 요약 보고
[2분기 만족도 조사 요약]

- 응답 수: 200
- 만족 비율: 85%
- 지난 분기보다 크게 올랐습니다.

■ 자료 3. 만족도 지표 정의
[만족도 지표 정의]

- 만족 비율은 매우 만족과 만족 응답을 합쳐 전체 응답 수로 나눈 비율입니다.
- 보통은 만족으로 세지 않습니다.
- 응답 수가 100에 못 미치면 참고용으로만 씁니다.',
    '자료를 검토해 요약 보고의 만족 비율이 정의대로 계산되었는지 확인하고, 바로잡은 수치와 보고를 어떻게 고칠지 정리한 글을 작성하세요.',
    '- 요약의 만족 비율은 보통 응답까지 만족으로 세어 계산한 값입니다. (자료: "- 만족 비율: 85%")',
    '48 + 72 + 50 + 22 + 8 = 200
48 + 72 = 120
120 / 200 = 60%
48 + 72 + 50 = 170
170 / 200 = 85%',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '이용 만족도 조사 결과 요약의 수치 확인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '요약 보고에 적힌 만족 비율 값을 찾았는가', '85', NULL, 25),
    ('JUDGE', '만족 비율이 정의대로 계산되었는지 확인했는가', NULL, '["매우 만족과 만족을 합쳐 전체 응답 수로 나눈다", "요약의 값이 보통까지 넣은 값임을 계산으로 보인다"]', 30),
    ('JUDGE', '바로잡은 수치를 제시했는가', NULL, '["정의대로 계산한 만족 비율을 적는다", "지난 분기보다 올랐다는 해석을 다시 확인해야 한다고 적는다"]', 25),
    ('JUDGE', '보고를 어떻게 고칠지 정리했는가', NULL, '["요약의 수치를 바로잡는다", "응답별 수를 함께 싣는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '매장별 일 매출 집계표 합계 검산',
    '■ 상황
매장 네 곳을 운영하는 직원 33명 규모의 베이커리 회사입니다. 본사 데이터 담당자가 매일 아침 전날 매출을 집계해 대표에게 보냅니다. 어제 집계표의 합계가 은행 입금액과 다르다는 회계 담당자의 연락을 받고 아래 자료를 모았습니다.

■ 자료 1. 6월 10일 매장별 매출 집계표
[6월 10일 매장별 매출, 단위: 원]

매장 | 매출
본점 | 1,840,000
역삼점 | 1,260,000
성수점 | 980,000
판교점 | 1,120,000
합계 | 4,080,000

■ 자료 2. 은행 입금 확인 내역
[6월 10일 매출 입금 확인]

- 카드와 현금 입금 합계: 5,200,000원
- 매장 네 곳의 입금이 모두 확인되었습니다.

■ 자료 3. 집계표 작성 메모
[집계표 작성 메모]

- 판교점은 5월에 새로 열어 표의 마지막 줄에 추가했습니다.
- 합계 칸의 수식은 4월에 만든 것을 그대로 씁니다.',
    '자료를 검토해 집계표의 합계가 입금액과 다른 원인을 찾고, 집계표를 어떻게 고칠지 정리한 글을 작성하세요.',
    '- 집계표의 합계는 새로 추가한 매장을 빼고 세 매장만 더한 값입니다. (자료: "합계 | 4,080,000")
- 매장을 추가하기 전에 만든 수식이라 마지막 줄이 합계 범위에 들어가지 않았습니다. (자료: "- 합계 칸의 수식은 4월에 만든 것을 그대로 씁니다.")',
    '1,840,000 + 1,260,000 + 980,000 + 1,120,000 = 5,200,000
1,840,000 + 1,260,000 + 980,000 = 4,080,000
5,200,000 - 4,080,000 = 1,120,000',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '매장별 일 매출 집계표 합계 검산')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '집계표의 합계 칸에 적힌 값을 찾았는가', '4,080,000', NULL, 25),
    ('JUDGE', '합계가 입금액과 다른 원인을 검산으로 찾았는가', NULL, '["네 매장의 매출을 직접 더해 입금액과 같다는 점을 확인한다", "집계표의 합계가 그 값과 다름을 짚는다", "수식이 매장 추가 전에 만든 것이라는 메모를 든다"]', 30),
    ('JUDGE', '집계표를 어떻게 고칠지 정했는가', NULL, '["합계 범위에 모든 매장이 들어가게 수식을 고친다", "5월 이후의 집계표도 다시 확인한다"]', 25),
    ('JUDGE', '재발 방지 방법을 적었는가', NULL, '["입금액과 합계를 매일 대조한다", "매장을 추가할 때 수식을 점검하는 절차를 둔다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '소식지 발송 대상 수 산정 검토',
    '■ 상황
직원 24명이 일하는 독립 서점 연합의 온라인 서점 운영 회사입니다. 다음 주 신간 소식지를 보내려고 발송 대상 명단을 만들었습니다. 발송 건수에 따라 요금이 나가므로 데이터 담당자가 대상 수를 다시 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 발송 대상 명단 정제 기록
[6월 소식지 발송 명단 정제 기록]

단계 | 건수
회원 명단에서 뽑은 전자우편 주소 | 12,600
같은 주소가 겹친 건수 | 900
수신을 거부한 회원의 주소 | 1,300

■ 자료 2. 소식지 발송 계획서
[6월 신간 소식지 발송 계획]

- 발송 대상: 11,700명
- 발송 일시: 6월 18일 오전 10시
- 한 건 요금: 5원
- 예상 요금: 58,500원

■ 자료 3. 소식지 발송 기준
[소식지 발송 기준]

- 같은 주소로는 한 번만 보냅니다.
- 수신을 거부한 회원에게는 보내지 않습니다.
- 발송 대상 수는 두 가지를 모두 뺀 뒤의 수입니다.',
    '자료를 검토해 발송 계획서의 대상 수가 기준에 맞는지 확인하고, 계획서를 어떻게 고쳐야 하는지 정리한 글을 작성하세요.',
    '- 계획서의 대상 수는 겹친 주소만 빼고 수신 거부 회원은 빼지 않은 수입니다. (자료: "- 발송 대상: 11,700명")',
    '12,600 - 900 = 11,700
12,600 - 900 - 1,300 = 10,400
10,400 != 11,700
11,700 * 5 = 58,500',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '소식지 발송 대상 수 산정 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '발송 계획서에 적힌 발송 대상 수를 찾았는가', '11,700', NULL, 25),
    ('JUDGE', '대상 수가 기준에 맞는지 계산으로 확인했는가', NULL, '["뽑은 주소에서 겹친 건수와 수신 거부 건수를 모두 뺀다", "계획서의 수가 수신 거부를 빼지 않은 값임을 짚는다"]', 30),
    ('JUDGE', '계획서를 어떻게 고칠지 정리했는가', NULL, '["대상 수를 바로잡는다", "예상 요금을 다시 계산한다"]', 25),
    ('JUDGE', '그대로 보냈을 때의 문제를 짚었는가', NULL, '["수신을 거부한 회원에게 소식지가 나가게 된다는 점을 적는다", "발송 전에 명단을 다시 확인하는 절차를 제안한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '월간 재구매율 보고 수치 재확인',
    '■ 상황
직원 19명이 일하는 수제 비누 온라인 판매 회사입니다. 데이터 담당자가 매달 재구매율을 계산해 대표에게 보고합니다. 이번 달 재구매율이 지난달보다 크게 올랐다는 보고를 본 마케팅 담당자가 계산 근거를 물어 와 아래 자료를 모았습니다.

■ 자료 1. 5월 구매 고객 집계
[5월 구매 고객 집계, 주문 데이터 추출]

항목 | 값
5월에 구매한 고객 수 | 4,000
이 중 이전에도 구매한 적이 있는 고객 수 | 1,000
4월에 구매한 고객 수 | 2,500

■ 자료 2. 5월 지표 보고 메일
보낸 사람: 데이터 담당 설윤아
받는 사람: 대표
제목: 5월 주요 지표 보고

- 5월 재구매율: 40%
- 4월 재구매율: 24%
재구매율이 크게 올라 정기 할인 행사의 효과가 있었던 것으로 보입니다.

■ 자료 3. 재구매율 정의
[지표 정의: 재구매율]

- 그 달에 구매한 고객 가운데 이전에도 구매한 적이 있는 고객의 비율
- 분모는 그 달에 구매한 고객 수입니다.
- 지난달 고객 수는 계산에 쓰지 않습니다.',
    '자료를 검토해 보고된 5월 재구매율이 정의대로 계산되었는지 확인하고, 대표에게 정정해 알릴 내용을 정리한 글을 작성하세요.',
    '- 보고된 재구매율은 분모에 4월 구매 고객 수를 넣어 계산한 값입니다. (자료: "- 5월 재구매율: 40%")',
    '1,000 / 4,000 = 25%
1,000 / 2,500 = 40%
1,000 / 4,000 != 40%',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '월간 재구매율 보고 수치 재확인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '지표 보고 메일에 적힌 5월 재구매율 값을 찾았는가', '40', NULL, 25),
    ('JUDGE', '재구매율이 정의대로 계산되었는지 확인했는가', NULL, '["정의의 분모로 재구매율을 다시 계산한다", "보고된 값이 어떤 분모로 나온 것인지 밝힌다"]', 30),
    ('JUDGE', '대표에게 정정해 알릴 내용을 정리했는가', NULL, '["바로잡은 재구매율을 적는다", "지난달과 견준 변화가 크지 않다는 점을 적는다", "행사 효과라는 해석을 다시 판단한다"]', 25),
    ('JUDGE', '계산 실수를 막을 방법을 적었는가', NULL, '["계산식을 정의와 함께 적어 두는 방법을 제안한다", "보고 전에 다른 사람이 확인하는 절차를 둔다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '고객 만족도 설문 유효 응답 수 재집계',
    '■ 상황
회원 9만 명인 직원 33명 규모의 온라인 영어 회화 수업 회사입니다. 분기마다 고객 만족도 설문을 돌리고 결과를 전사에 공유합니다. 이번 분기 보고서의 응답자 수가 설문 도구 화면과 다르다는 지적이 나와 데이터 담당자가 아래 자료를 모았습니다.

■ 자료 1. 설문 응답 정제 기록
[2분기 만족도 설문 응답 정제 기록]

단계 | 건수
받은 응답 | 1,540
같은 회원의 중복 응답 | 120
모든 문항에 같은 답을 고른 무효 응답 | 68

■ 자료 2. 2분기 만족도 보고서 요약
[2분기 고객 만족도 보고서 요약]

- 유효 응답: 1,420명
- 평균 만족도: 4.2점
- 추천 의향 있음: 71%
- 조사 기간: 6월 1일 ~ 6월 14일

■ 자료 3. 설문 집계 기준
[설문 집계 기준, 데이터팀]

- 같은 회원이 여러 번 답하면 마지막 응답만 남깁니다.
- 모든 문항에 같은 답을 고른 응답은 무효로 보고 뺍니다.
- 보고서의 유효 응답은 위 두 가지를 모두 뺀 수입니다.',
    '자료를 검토해 보고서의 유효 응답 수가 집계 기준에 맞는지 확인하고, 보고서를 어떻게 고쳐야 하는지 정리한 글을 작성하세요.',
    '- 보고서의 유효 응답은 중복만 빼고 무효 응답은 빼지 않은 수입니다. (자료: "- 유효 응답: 1,420명")',
    '1,540 - 120 = 1,420
1,540 - 120 - 68 = 1,352
1,352 != 1,420',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '고객 만족도 설문 유효 응답 수 재집계')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '만족도 보고서 요약에 적힌 유효 응답 수를 찾았는가', '1,420', NULL, 25),
    ('JUDGE', '유효 응답 수가 기준에 맞는지 계산으로 확인했는가', NULL, '["받은 응답에서 중복과 무효를 모두 빼 유효 응답 수를 구한다", "보고서의 수가 무효 응답을 빼지 않은 값임을 짚는다"]', 30),
    ('JUDGE', '보고서를 어떻게 고칠지 정리했는가', NULL, '["유효 응답 수를 바로잡는다", "평균 만족도와 추천 의향도 다시 계산해야 한다고 적는다"]', 25),
    ('JUDGE', '같은 실수를 막을 방법을 적었는가', NULL, '["정제 단계별 건수를 보고서에 함께 싣는다", "집계 기준을 확인하는 사람을 정한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '주간 매출 보고서의 객단가 수치 검증',
    '■ 상황
직원 26명이 일하는 수입 차 전문 온라인 쇼핑몰 회사입니다. 데이터 담당자가 매주 월요일 대표에게 주간 매출 보고 메일을 보냅니다. 이번 주 보고에서 객단가가 크게 올랐다는 내용을 본 대표가 근거를 다시 확인해 달라고 요청해 아래 자료를 모았습니다.

■ 자료 1. 주간 매출 집계표
[4월 3주 매출 집계, 주문 데이터베이스 추출]

구분 | 주문 수 | 매출(원)
정기 구독 | 240 | 6,000,000
일반 주문 | 380 | 12,600,000
합계 | 620 | 18,600,000

■ 자료 2. 주간 매출 보고 메일
보낸 사람: 데이터 담당 임채원
받는 사람: 대표
제목: 4월 3주 매출 보고

- 총매출: 18,600,000원
- 총주문: 620건
- 객단가: 32,000원
지난주 객단가 29,500원보다 크게 올랐습니다. 일반 주문의 고가 상품 판매가 늘어난 영향으로 보입니다.

■ 자료 3. 지표 정의 문서
[매출 지표 정의]

- 객단가: 기간 총매출을 기간 총주문 수로 나눈 값
- 정기 구독과 일반 주문을 모두 포함해 계산합니다.
- 환불된 주문은 매출과 주문 수에서 모두 뺍니다.',
    '자료를 검토해 보고 메일의 객단가가 맞는지 확인하고, 대표에게 다시 보낼 정정 내용과 앞으로의 확인 절차를 보고서로 작성하세요.',
    '- 메일의 객단가가 총매출을 총주문 수로 나눈 값보다 높게 적혀 있습니다. (자료: "- 객단가: 32,000원")',
    '18,600,000 / 620 = 30,000
30,000 != 32,000
6,000,000 + 12,600,000 = 18,600,000
240 + 380 = 620',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '주간 매출 보고서의 객단가 수치 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '보고 메일에 적힌 이번 주 객단가를 찾았는가', '32,000', NULL, 25),
    ('JUDGE', '메일의 객단가가 맞는지 계산으로 확인했는가', NULL, '["지표 정의대로 총매출을 총주문 수로 나눈다", "계산한 값과 메일의 값이 다름을 짚는다"]', 30),
    ('JUDGE', '대표에게 보낼 정정 내용을 정리했는가', NULL, '["바로잡은 객단가를 적는다", "지난주와 견준 변화가 얼마인지 다시 적는다", "고가 상품 영향이라는 해석을 그대로 둘지 판단한다"]', 25),
    ('JUDGE', '앞으로의 확인 절차를 제안했는가', NULL, '["보고 전에 집계표로 지표를 다시 계산하는 절차를 둔다", "계산을 자동으로 하는 방법을 제안한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '일별 매출 집계와 결제 원장 대조로 찾는 불일치 원인',
    '■ 상황
직원 32명이 일하는 생활용품 공동구매 커머스 회사입니다. 데이터팀 3명이 지난주 일별 주문·매출 집계를 만들어 경영 보고에 올렸는데, 결제 원장에서 뽑은 숫자와 맞지 않는다는 문의가 들어왔습니다. 대표가 오늘 중으로 원인 설명을 요청해 데이터팀이 아래 자료를 모았습니다.

■ 자료 1. 3월 4주 일별 주문·매출 집계표
[데이터팀 초안, 2026-03-30 작성]

요일 | 주문 수(건) | 매출액(원)
3월 23일 월 | 412 | 38,600,000
3월 24일 화 | 386 | 35,900,000
3월 25일 수 | 401 | 37,200,000
3월 26일 목 | 455 | 42,100,000
3월 27일 금 | 528 | 49,800,000
3월 28일 토 | 497 | 46,500,000
3월 29일 일 | 431 | 40,300,000
합계 | 3,110 | 290,400,000

■ 자료 2. 결제 원장 추출 쿼리
-- payment_ledger.sql (데이터팀 저장, 2026-03-30 실행)
SELECT
  DATE(paid_at) AS d,
  COUNT(*) AS orders,
  SUM(amount) AS amount
FROM payment_ledger
WHERE paid_at >= ''2026-03-23 00:00:00''
  AND paid_at < ''2026-03-30 00:00:00''
GROUP BY DATE(paid_at);

-- 실행 결과 요약 (2026-03-30 14:20 실행)
기간: 2026-03-23 ~ 2026-03-29
총 주문 수: 3,087건
결제 금액 합계: 291,750,000원

■ 자료 3. 주문 적재 배치 실행 로그
[order-load 배치 로그]
2026-03-26 03:10:22 INFO load start date=2026-03-25 rows=401
2026-03-26 03:18:47 WARN load retry date=2026-03-25 rows=45
2026-03-27 03:11:05 INFO load start date=2026-03-26 rows=455
2026-03-28 03:09:58 INFO load start date=2026-03-27 rows=528
2026-03-29 03:12:41 INFO load start date=2026-03-28 rows=497
2026-03-30 03:13:19 INFO load start date=2026-03-29 rows=431

■ 자료 4. 데이터팀 메일
보낸 사람: 데이터팀 정훈
받는 사람: 운영팀
제목: 3월 4주 주문·매출 수치 확인 요청

안녕하세요, 데이터팀 정훈입니다.
지난주 일별 집계와 결제 원장 요약의 주문 수가 23건 차이 납니다.
집계표는 사내 시스템 시각 기준으로 뽑았고, 원장은 쿼리 실행 시각대로 추출했습니다.
두 시스템의 시간대 기준이 같은지 확인 부탁드립니다.
또한 3월 26일 새벽 배치에 재시도 기록이 있어 그 부분도 확인해 주시면 좋겠습니다.',
    '자료를 검토해 집계표와 결제 원장 수치가 다른 원인을 정리하고, 오늘 할 조치와 재발 방지 방법을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 결제 원장 요약의 총 주문 수가 집계표 합계 3,110건과 달라 23건의 차이가 발생합니다. (자료: "총 주문 수: 3,087건")
- 3월 25일치 적재가 재시도로 45건 더 들어갔다는 뜻으로, 중복 집계 여부를 확인해야 합니다. (자료: "WARN load retry date=2026-03-25 rows=45")',
    '412 + 386 + 401 + 455 + 528 + 497 + 431 = 3,110
38,600,000 + 35,900,000 + 37,200,000 + 42,100,000 + 49,800,000 + 46,500,000 + 40,300,000 = 290,400,000
3,110 != 3,087
290,400,000 != 291,750,000
3,110 - 3,087 = 23',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '일별 매출 집계와 결제 원장 대조로 찾는 불일치 원인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '결제 원장 추출 요약에 적힌 총 주문 수 값을 표의 합계와 대조해 확인했는가', '3,087', NULL, 20),
    ('FIND', '배치 실행 로그에서 재시도로 다시 들어간 주문 건수로 표기된 값을 찾았는가', '45', NULL, 20),
    ('JUDGE', '집계표와 결제 원장 수치가 다른 원인을 자료 근거로 설명했는가', NULL, '["집계표 합계 3,110건과 원장 요약 3,087건의 차이를 수치로 지적한다", "두 시스템의 시간대 기준이 같은지 메일 내용을 근거로 확인한다", "3월 26일 새벽 배치 재시도 기록을 원인 후보로 든다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["원장 기준 수치를 먼저 확정하는 일을 앞세운다", "중복 적재된 3월 25일 데이터를 다시 세는 방법을 제시한다"]', 20),
    ('JUDGE', '재발을 막을 확인 계획을 적었는가', NULL, '["배치 재시도 여부를 자동으로 확인하는 방법을 제안한다", "다음 주 집계를 다시 만들어 원장과 대조할 시점을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '매체별 광고 전환 집계와 정산 건수의 불일치 확인',
    '■ 상황
직원 32명이 일하는 생활용품 온라인 쇼핑몰 데이터팀입니다. 지난주 광고 매체에서 발생한 전환 건수와 정산 건수가 달라 광고주에게 보고할 수 없습니다. 담당 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 매체별 광고 전환 집계 표
[3월 1주~2주 매체별 광고 전환 집계, 데이터팀 작성]

매체 | 노출 수 | 클릭 수 | 전환 건수 | 광고비(원)
검색광고 | 412,000 | 8,600 | 344 | 1,720,000
소셜 광고 | 655,000 | 9,340 | 281 | 1,401,000
비디오 광고 | 328,000 | 4,150 | 97 | 622,500
합계 | 1,395,000 | 22,090 | 722 | 3,743,500

■ 자료 2. 전환 추적 태그 설정 파일
# tag-config/tracking.yml (3월 1일 배포본)
tracking:
  conversion-event: add-to-cart
  session-window-minutes: 30
  dedupe-by-session: false

■ 자료 3. 정산 시스템 메일
보낸 사람: 정산팀 오세훈
받는 사람: 데이터팀
제목: 3월 2주 광고 정산 건수 확인 요청

안녕하세요, 정산팀 오세훈입니다.
3월 2주 광고 매체 정산 건수는 총 689건으로 집계되었습니다.
데이터팀 표의 합계와 33건 차이가 납니다.
매체별로 몇 건씩 빠져 있는지 확인 부탁드립니다.

■ 자료 4. 데이터팀 회의록
일시: 2026-03-16 14:00
참석: 데이터팀 3명, 정산팀 1명

- 표의 전환 건수는 장바구니 담기 이벤트를 기준으로 셉니다.
- 정산 시스템은 주문 완료 이벤트만 전환으로 인정합니다.
- 광고 매체별 집계는 매일 09:00에 자동 실행됩니다.
- 광고비는 매체별 청구 금액을 그대로 적었습니다.',
    '자료를 검토해 전환 건수 차이가 난 원인을 정리하고, 오늘 할 조치와 재발 방지 방법을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 표의 전환 건수는 장바구니 담기를 기준으로 세어 정산 시스템의 주문 완료 기준과 다릅니다. (자료: "conversion-event: add-to-cart")
- 중복 제거 설정이 꺼져 있어 같은 세션에서 전환이 두 번 집계될 수 있습니다. (자료: "dedupe-by-session: false")',
    '344 + 281 + 97 = 722
689 != 722
1,720,000 + 1,401,000 + 622,500 = 3,743,500',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '매체별 광고 전환 집계와 정산 건수의 불일치 확인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '정산 메일의 총 전환 건수를 찾았는가', '689', NULL, 25),
    ('JUDGE', '전환 건수 차이가 난 원인을 자료 근거로 설명했는가', NULL, '["표의 집계 기준과 정산 시스템의 인정 기준이 다름을 지적한다", "중복 제거 설정 상태를 근거로 든다", "표의 합계와 정산 건수를 함께 인용한다"]', 30),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["집계 기준을 하나로 통일하는 일을 먼저 제시한다", "이미 집계된 건수를 어떻게 다시 세울지 적는다"]', 25),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["매체별 건수를 다시 계산해 대조하는 방법을 적는다", "다시 확인할 시점을 정한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '클릭 수 vs 노출 수 대조로 퍼널 지표 불일치 찾기',
    '■ 상황
직원 32명이 일하는 생활용품 커머스 회사입니다. 이번 주 화요일부터 장바구니 화면의 결제 완료율이 평소보다 12%포인트 낮게 집계됩니다. 데이터팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 퍼널 지표 집계 표
[3월 1주 일별 퍼널, 데이터웨어하우스 자동 집계]

날짜 | 세션 수 | 장바구니 담기 | 결제 완료
3월 2일(월) | 41,200 | 5,150 | 3,980
3월 3일(화) | 43,650 | 2,780 | 2,140
3월 4일(수) | 42,980 | 5,010 | 3,860
합계 | 127,830 | 12,940 | 9,980

■ 자료 2. 트래킹 이벤트 설정 파일
# analytics/tracking-config.yml (3월 2일 배포본)
events:
  - name: cart_add
    screen: product_detail
    trigger: button_click
  - name: purchase_start
    screen: checkout
    trigger: page_view

■ 자료 3. 데이터팀 메일
보낸 사람: 데이터팀 정훈
받는 사람: 그로스팀
제목: 3월 1주 퍼널 지표 확인 요청

안녕하세요, 그로스팀입니다.
3월 1주 장바구니 담기 이벤트가 전 주보다 2,470건 줄어든 것으로 집계되었습니다.
장바구니 담기에서 결제 완료까지는 그대로였습니다.
3월 2일 배포 때 화면 이름이 바뀌었지만 이벤트 이름은 유지했다고 합니다.
확인 부탁드립니다.',
    '자료를 검토해 화요일 장바구니 담기 지표가 낮게 집계된 원인을 정리하고, 오늘 확인할 항목과 우선순위를 보고서 형식으로 제출하세요.',
    '- 화요일 담기 건수가 전 주 화요일과 비교해 줄었다는 표현이지만, 자료에는 전 주 수치가 없어 실제 감소 폭을 확인할 수 없습니다. (자료: "3월 1주 장바구니 담기 이벤트가 전 주보다 2,470건 줄어든 것으로 집계되었습니다.")',
    '41,200 + 43,650 + 42,980 = 127,830
5,150 + 2,780 + 5,010 = 12,940
3,980 + 2,140 + 3,860 = 9,980
5,150 - 2,780 = 2,370',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '클릭 수 vs 노출 수 대조로 퍼널 지표 불일치 찾기')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '집계 표에서 화요일 장바구니 담기 건수를 찾았는가', '2,780', NULL, 35),
    ('JUDGE', '화요일 수치가 낮은 이유를 자료 근거로 설명했는가', NULL, '["화요일 담기 2,780건이 월·수요일과 얼마나 다른지 수치로 비교한다", "트래킹 설정 파일의 이벤트 이름과 화면 이름을 대조해 확인한다"]', 40),
    ('JUDGE', '오늘 확인할 항목과 우선순위를 정했는가', NULL, '["이벤트 수집 상태 확인을 먼저 할 일로 제시한다", "전 주 수치를 함께 확인해 감소 폭을 계산할 것을 요청한다"]', 25)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '배송 완료 주문 집계와 정산 건수가 다른 원인 찾기',
    '■ 상황
식자재 배송 전문 회사로, 직원 32명이 데이터팀과 정산팀에서 나뉘어 일합니다. 주문 원장을 매일 새벽에 읽어 정산 표를 만드는 자동 배치가 3월 10일과 11일에 연이어 실패했습니다. 정산팀이 만든 주간 집계와 데이터 파이프라인 기록의 건수가 서로 다르게 나와, 어느 숫자를 기준으로 정산해야 할지 판단이 필요한 상황입니다.

■ 자료 1. 주문 원장 추출 배치 실행 로그
[2024-03-10 02:00:01] job=daily_order_extract status=START window=24h
[2024-03-10 02:00:07] source=order_master rows_read=12480
[2024-03-10 03:07:12] error batch=delivery_sync failed_rows=550 target=settlement_daily
[2024-03-10 03:07:15] job=daily_order_extract status=END rows_read=12480 rows_written=11930 failed=550
[2024-03-11 02:00:01] job=daily_order_extract status=START window=24h
[2024-03-11 02:00:07] source=order_master rows_read=13065
[2024-03-11 03:07:12] error batch=delivery_sync failed_rows=612 target=settlement_daily
[2024-03-11 03:07:15] job=daily_order_extract status=END rows_read=13065 rows_written=12453 failed=612

■ 자료 2. 정산팀 주간 집계 표
| 구분 | 건수 |
| --- | --- |
| 주문 원장 읽기 | 12480 |
| 정산 반영 | 11994 |
| 제외(취소·환불) | 486 |

집계 기준일: 3월 10일
담당: 정산팀 김세훈

■ 자료 3. 데이터 품질 점검 메일
보낸 사람: 운영팀 박지연
받는 사람: 데이터팀
제목: 3월 10일 배치 실패 재실행 결과 공유

3월 10일 새벽 배치에서 실패한 550건을 확인했습니다. 03시 재실행에서 214건, 04시 재실행에서 187건이 다시 실패했습니다. 남은 건은 수동 처리 대기입니다.

실패 사유는 대부분 상태 코드 매핑 실패로 보입니다. 주문 상태 코드는 1번 결제 대기, 2번 배송 중, 3번 취소, 4번 환불로 정의되어 있는데, 미분류 코드가 64건 들어와 있었습니다.

정산팀에는 재실행 후에도 반영되지 않은 건수를 함께 알려주셔야 주간 집계를 맞출 수 있습니다.

■ 자료 4. 주문 상태 코드 정의표
| 코드 | 의미 |
| --- | --- |
| 1 | 결제 대기 |
| 2 | 배송 중 |
| 3 | 취소 |
| 4 | 환불 |
| 5 | 배송 완료 |

코드 6 이상은 정의되지 않았습니다.
최종 수정: 2024년 1월 8일 데이터팀',
    '자료를 검토해 주문 원장 읽기 건수와 정산 반영 건수가 다른 원인을 정리하고, 오늘 취할 조치와 우선순위를 정해 보고서 형식으로 제출하세요. 숫자 근거를 함께 적어 주세요.',
    '- 로그의 실패 건수 55건과 정산 표의 제외 486건이 달라, 어느 집계를 쓸지 판단해야 합니다. (자료: "[2024-03-10 03:07:15] job=daily_order_extract status=END rows_read=12480 rows_written=11930 failed=550")
- 정산 표의 제외 건수는 로그 실패 550건과 맞지 않습니다. (자료: "| 제외(취소·환불) | 486 |")
- 메일의 상태 코드 번호와 정의표의 코드 번호가 달라, 매핑 실패 원인을 확인할 수 없습니다. (자료: "3번 취소, 4번 환불로 정의되어 있는데")',
    '12480 - 550 = 11930
11994 + 486 = 12480
550 != 486
13065 - 612 = 12453',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '배송 완료 주문 집계와 정산 건수가 다른 원인 찾기')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '3월 10일 배치에서 실패한 건수를 로그에 적힌 그대로 답했는가', '550', NULL, 20),
    ('FIND', '정산팀 주간 집계 표의 제외 건수를 그대로 답했는가', '486', NULL, 20),
    ('JUDGE', '집계 건수가 다른 원인을 자료의 수치로 설명했는가', NULL, '["로그의 읽기·쓰기·실패 건수와 정산 표의 반영·제외 건수를 함께 인용한다", "두 집계가 서로 다른 숫자를 낸다는 점을 지적한다"]', 25),
    ('JUDGE', '오늘 취할 조치와 우선순위를 정했는가', NULL, '["실패 건수를 다시 세어 정산 표를 맞추는 작업을 먼저 두는다", "미분류 상태 코드를 정의표에 추가하는 조치를 함께 적는다"]', 20),
    ('JUDGE', '재발 방지와 검증 계획을 포함했는가', NULL, '["상태 코드 매핑 실패를 줄이는 방법을 제시한다", "다음 배치 실행 후 건수를 다시 확인하는 시점을 정한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 데이터 / 중급 (6개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '광고 채널별 가입 성과 보고의 기여 기준 검토',
    '■ 상황
월 광고비 3,000만 원을 쓰는 직원 50명 규모의 외국어 회화 앱 회사입니다. 마케팅팀이 채널별 가입 성과를 근거로 검색 광고 예산을 두 배로 늘리자고 제안했습니다. 데이터팀이 성과 보고의 집계 방식을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 채널별 가입 성과 보고
[5월 채널별 가입 성과, 마케팅팀 집계]

채널 | 광고비(원) | 가입 수
검색 광고 | 12,000,000 | 4,000
영상 광고 | 10,000,000 | 2,000
제휴 블로그 | 8,000,000 | 1,600
합계 | 30,000,000 | 7,600

■ 자료 2. 가입 원장 집계
[5월 가입 원장 집계]

항목 | 값
5월 전체 가입 수 | 6,000
이 중 광고를 거치지 않은 가입 수 | 800

■ 자료 3. 성과 집계 방식 메모
[채널별 성과 집계 방식]

- 가입 전 30일 안에 그 채널의 광고를 한 번이라도 본 가입자를 그 채널의 가입으로 셉니다.
- 여러 채널의 광고를 본 가입자는 채널마다 한 번씩 셉니다.

■ 자료 4. 성과 분석 기준
[광고 성과 분석 기준]

- 가입 한 건은 한 채널에만 붙입니다.
- 채널별 가입 수의 합은 광고를 거친 전체 가입 수와 같아야 합니다.
- 예산을 옮길 때는 이 기준으로 다시 계산한 값을 씁니다.',
    '자료를 검토해 채널별 가입 수가 분석 기준에 맞게 집계되었는지 확인하고, 겹쳐 세어진 규모와 예산 증액 제안에 대한 의견을 보고서로 작성하세요.',
    '- 채널별 가입 수의 합이 광고를 거친 전체 가입 수보다 많습니다. (자료: "합계 | 30,000,000 | 7,600")
- 한 가입자를 여러 채널에 겹쳐 세는 방식이라 분석 기준과 다릅니다. (자료: "- 여러 채널의 광고를 본 가입자는 채널마다 한 번씩 셉니다.")',
    '4,000 + 2,000 + 1,600 = 7,600
6,000 - 800 = 5,200
7,600 - 5,200 = 2,400
7,600 != 5,200',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '광고 채널별 가입 성과 보고의 기여 기준 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '가입 원장 집계에서 5월 전체 가입 수를 찾았는가', '6,000', NULL, 15),
    ('FIND', '성과 보고에서 채널별 가입 수의 합계를 찾았는가', '7,600', NULL, 15),
    ('JUDGE', '가입 수가 기준에 맞게 집계되었는지 확인했는가', NULL, '["광고를 거친 전체 가입 수를 원장으로 계산한다", "채널별 가입 수의 합과 견줘 차이를 구한다", "겹쳐 세는 집계 방식을 원인으로 든다"]', 30),
    ('JUDGE', '예산 증액 제안에 대한 의견을 냈는가', NULL, '["지금 수치로는 채널별 효과를 견줄 수 없다는 점을 적는다", "기준대로 다시 집계한 뒤 판단하자고 제안한다"]', 20),
    ('JUDGE', '다시 집계하는 방법을 적었는가', NULL, '["가입 한 건을 한 채널에 붙이는 규칙을 정한다", "채널별 합이 전체와 같은지 확인하는 단계를 둔다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '간편 가입 도입 뒤 회원 수 집계 검증',
    '■ 상황
회원 수를 투자자에게 매달 보고하는 직원 45명 규모의 운동 기록 앱 회사입니다. 지난달 간편 가입 방식을 추가한 뒤 회원 수가 한 달 만에 크게 늘었다고 보고했는데, 이용 지표는 그만큼 늘지 않았습니다. 데이터팀이 회원 집계를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 회원 수 집계
[회원 수 집계, 2026-06-01 기준]

항목 | 값
회원 표의 계정 수 | 468,000
한 달 전 계정 수 | 390,000
5월 신규 계정 가운데 간편 가입 | 61,000

■ 자료 2. 중복 계정 점검 결과
[같은 전화번호를 쓰는 계정 점검]

- 전화번호가 같은 계정 묶음: 46,800개
- 묶음 하나는 계정 2개로 이루어져 있습니다.
- 묶음의 대부분은 기존 계정과 간편 가입 계정의 짝입니다.

■ 자료 3. 투자자 보고 자료 발췌
[5월 투자자 보고 발췌]

- 회원 수: 468,000명
- 한 달 동안 20% 늘었습니다.
- 간편 가입 도입의 효과로 봅니다.

■ 자료 4. 회원 지표 정의
[회원 지표 정의]

- 회원 수는 사람 기준으로 셉니다.
- 같은 사람이 계정을 여러 개 가지면 한 명으로 셉니다.
- 같은 전화번호를 쓰는 계정은 같은 사람으로 봅니다.',
    '자료를 검토해 보고된 회원 수가 지표 정의에 맞는지 확인하고, 바로잡은 회원 수와 증가율, 투자자 보고를 어떻게 고칠지 보고서로 작성하세요.',
    '- 같은 사람의 계정이 두 개씩 있는 묶음이라 그 수만큼 회원 수가 겹쳐 세어졌습니다. (자료: "- 전화번호가 같은 계정 묶음: 46,800개")
- 보고된 회원 수는 사람이 아니라 계정을 센 값입니다. (자료: "- 회원 수: 468,000명")',
    '468,000 - 46,800 = 421,200
421,200 - 390,000 = 31,200
31,200 / 390,000 = 8%
468,000 - 390,000 = 78,000
78,000 / 390,000 = 20%',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '간편 가입 도입 뒤 회원 수 집계 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '점검 결과에서 전화번호가 같은 계정 묶음의 수를 찾았는가', '46,800', NULL, 20),
    ('JUDGE', '보고된 회원 수가 정의에 맞는지 확인했는가', NULL, '["정의가 사람 기준이라는 점을 인용한다", "계정 수에서 겹친 수를 빼 사람 기준 회원 수를 구한다"]', 30),
    ('JUDGE', '바로잡은 증가율을 계산했는가', NULL, '["사람 기준 회원 수로 한 달 증가 수를 구한다", "증가율을 계산해 보고된 값과 견준다"]', 30),
    ('JUDGE', '투자자 보고를 어떻게 고칠지 정했는가', NULL, '["회원 수와 증가율을 바로잡아 다시 알린다", "간편 가입의 효과에 대한 해석을 고친다", "중복 계정을 합치는 계획을 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '구매 과정 단계별 전환율 보고 검증',
    '■ 상황
월 방문 8만 회 규모의 직원 43명 규모의 맞춤 안경 온라인 판매 회사입니다. 제품팀이 장바구니에서 결제로 넘어가는 비율이 너무 낮다며 결제 화면 개편을 준비하고 있습니다. 데이터팀이 그 근거가 된 보고를 원본 집계와 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 5월 구매 과정 단계별 집계
[5월 구매 과정 집계, 방문 기준]

단계 | 방문 수
사이트 방문 | 80,000
상품 상세 조회 | 32,000
장바구니 담기 | 9,600
결제 완료 | 4,800

■ 자료 2. 제품팀 개편 제안서 발췌
[결제 화면 개편 제안서 발췌]

- 장바구니에서 결제 완료로 넘어가는 비율: 15%
- 업계 평균 45%에 크게 못 미칩니다.
- 결제 화면을 먼저 개편하는 것을 제안합니다.

■ 자료 3. 전환율 계산 기준
[전환율 계산 기준]

- 단계 전환율은 그 단계의 방문 수를 바로 앞 단계의 방문 수로 나눈 비율입니다.
- 두 단계 이상 건너뛴 비율은 따로 이름을 붙여 적습니다.
- 개편 우선순위는 전환율이 가장 낮은 단계부터 정합니다.

■ 자료 4. 업계 비교 자료
[안경 온라인 판매 업계 평균, 외부 조사]

단계 | 평균 전환율
방문 → 상품 상세 조회 | 45%
상품 상세 조회 → 장바구니 담기 | 40%
장바구니 담기 → 결제 완료 | 45%',
    '자료를 검토해 제안서의 전환율이 계산 기준에 맞는지 확인하고, 어느 단계를 먼저 개편해야 하는지 근거와 함께 보고서로 작성하세요.',
    '- 제안서의 비율은 결제 완료를 장바구니가 아닌 상품 상세 조회 수로 나눈 값입니다. (자료: "- 장바구니에서 결제 완료로 넘어가는 비율: 15%")
- 상품 상세 조회에서 장바구니로 넘어가는 비율이 세 단계 가운데 가장 낮습니다. (자료: "장바구니 담기 | 9,600")',
    '4,800 / 9,600 = 50%
4,800 / 32,000 = 15%
9,600 / 32,000 = 30%
32,000 / 80,000 = 40%
9,600 / 32,000 < 40%',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '구매 과정 단계별 전환율 보고 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '단계별 집계에서 장바구니 담기 방문 수를 찾았는가', '9,600', NULL, 15),
    ('FIND', '단계별 집계에서 결제 완료 방문 수를 찾았는가', '4,800', NULL, 15),
    ('JUDGE', '제안서의 전환율이 기준에 맞는지 확인했는가', NULL, '["기준대로 장바구니에서 결제 완료로 넘어가는 비율을 다시 계산한다", "제안서의 값이 어떤 수로 나눈 것인지 밝힌다"]', 25),
    ('JUDGE', '단계별 전환율을 모두 계산해 견주었는가', NULL, '["세 단계의 전환율을 각각 계산한다", "업계 평균과 견줘 가장 뒤처진 단계를 찾는다"]', 25),
    ('JUDGE', '어느 단계를 먼저 개편할지 판단했는가', NULL, '["전환율이 가장 낮은 단계를 기준에 따라 먼저 둔다", "결제 화면 개편을 미루자는 판단과 이유를 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '창고별 평균 배송 기간 보고의 이상 수치 조사',
    '■ 상황
창고 세 곳에서 전국으로 보내는 직원 57명 규모의 사무용품 배송 회사입니다. 주간 보고에서 전체 평균 배송 기간이 갑자기 2주 넘게 나와 경영진이 원인을 물었습니다. 데이터팀이 창고별 수치를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 창고별 배송 기간 집계
[6월 2주 창고별 배송 기간, 물류 시스템 추출]

창고 | 배송 건수 | 평균 배송 기간
수도권 창고 | 6,200 | 2.0
중부 창고 | 3,100 | 2.5
남부 창고 | 2,700 | 48

■ 자료 2. 주간 물류 보고
[6월 2주 물류 보고]

- 전체 평균 배송 기간: 17.5일
- 계산 방법: 창고 3곳의 평균 배송 기간을 더해 나눔
- 남부 창고의 배송이 크게 늦어진 것으로 보입니다.
- 남부 창고 인력 충원을 건의합니다.

■ 자료 3. 남부 창고 시스템 교체 안내
[남부 창고 시스템 교체 안내, 2026-06-05]

- 6월 8일부터 남부 창고는 새 물류 시스템을 씁니다.
- 새 시스템은 배송 기간을 시간 단위로 기록합니다.
- 다른 창고는 기존대로 일 단위로 기록합니다.

■ 자료 4. 물류 지표 계산 기준
[물류 지표 계산 기준]

- 배송 기간은 일 단위로 맞춘 뒤 계산합니다.
- 전체 평균은 창고별 평균을 배송 건수로 가중해 구합니다.
- 단위가 다른 자료는 합치기 전에 바꿉니다.',
    '자료를 검토해 전체 평균 배송 기간이 크게 나온 원인을 정리하고, 바로잡은 수치와 인력 충원 건의에 대한 의견을 보고서로 작성하세요.',
    '- 남부 창고의 값은 시간 단위라 일 단위로 바꾸면 다른 창고와 비슷한 수준입니다. (자료: "남부 창고 | 2,700 | 48")
- 보고된 평균은 단위가 다른 값을 그대로 더해 건수 가중 없이 셋으로 나눈 값입니다. (자료: "- 전체 평균 배송 기간: 17.5일")',
    '(2.0 + 2.5 + 48) / 3 = 17.5
48 / 24 = 2
6,200 + 3,100 + 2,700 = 12,000
(6,200 * 2.0 + 3,100 * 2.5 + 2,700 * 2) / 12,000 < 2.5',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '창고별 평균 배송 기간 보고의 이상 수치 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '집계에서 남부 창고의 평균 배송 기간으로 적힌 값을 찾았는가', '48', NULL, 15),
    ('FIND', '주간 물류 보고에 적힌 전체 평균 배송 기간을 찾았는가', '17.5', NULL, 15),
    ('JUDGE', '평균이 크게 나온 원인을 자료 근거로 설명했는가', NULL, '["남부 창고가 시간 단위로 기록한다는 안내를 인용한다", "보고된 평균이 세 값을 그대로 더해 나눈 값임을 계산으로 보인다"]', 20),
    ('JUDGE', '바로잡은 수치를 계산했는가', NULL, '["남부 창고의 값을 일 단위로 바꾼다", "배송 건수로 가중한 전체 평균을 구한다"]', 20),
    ('JUDGE', '인력 충원 건의에 대한 의견을 냈는가', NULL, '["바로잡은 수치로는 남부 창고가 늦지 않다는 점을 적는다", "충원 건의를 보류하자는 판단과 이유를 적는다"]', 15),
    ('JUDGE', '재발 방지 방법을 제안했는가', NULL, '["자료를 합치기 전에 단위를 확인하는 절차를 둔다", "새 시스템의 기록 단위를 맞추는 방안을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '일별 주문 적재 건수와 원천 건수 대조',
    '■ 상황
하루 주문 5만 건을 다루는 직원 62명 규모의 식자재 배송 회사입니다. 데이터 창고의 6월 1일 주문 수가 주문 시스템 화면보다 적다는 영업팀 문의가 들어왔습니다. 데이터팀은 밤마다 도는 적재 작업을 의심하고 아래 자료를 모았습니다.

■ 자료 1. 주문 시스템 일별 주문 수
[주문 시스템 화면 기준, 한국 시간]

날짜 | 주문 수
6월 1일 | 48,200
6월 2일 | 51,000

■ 자료 2. 데이터 창고 일별 적재 건수
[warehouse.orders 일별 적재 건수]

날짜 | 적재 건수
6월 1일 | 43,700
6월 2일 | 55,500

■ 자료 3. 적재 작업 설정
# etl/orders_daily.yml (2026-05-28 수정)
source: order-db
target: warehouse.orders
partition-by: order_date
timezone: UTC
schedule: "0 1 * * *"

■ 자료 4. 데이터 창고 운영 기준
[데이터 창고 운영 기준]

- 날짜별로 나누는 표는 모두 한국 시간 기준으로 날짜를 정합니다.
- 적재 작업 설정을 바꾸면 이틀 치 건수를 원천과 대조합니다.
- 대조 결과는 변경 기록에 남깁니다.',
    '자료를 검토해 6월 1일 주문 수가 적게 보이는 원인을 정리하고, 이미 적재된 데이터를 어떻게 바로잡을지와 재발 방지 방법을 보고서로 작성하세요.',
    '- 적재 작업이 한국 시간이 아닌 기준으로 날짜를 나눠 밤 주문 일부가 다른 날짜로 들어갔습니다. (자료: "timezone: UTC")
- 6월 1일에서 빠진 만큼이 6월 2일 적재 건수에 더해져 있습니다. (자료: "6월 2일 | 55,500")',
    '48,200 - 43,700 = 4,500
55,500 - 51,000 = 4,500
48,200 + 51,000 = 99,200
43,700 + 55,500 = 99,200',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '일별 주문 적재 건수와 원천 건수 대조')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '데이터 창고에 적재된 6월 1일 건수를 찾았는가', '43,700', NULL, 25),
    ('JUDGE', '6월 1일 주문 수가 적게 보이는 원인을 자료 근거로 설명했는가', NULL, '["두 날짜의 원천 건수와 적재 건수 차이를 각각 계산한다", "이틀 합계는 같다는 점을 보여 누락이 아닌 날짜 밀림임을 설명한다", "적재 작업의 시간 기준 설정과 운영 기준을 나란히 인용한다"]', 35),
    ('JUDGE', '이미 적재된 데이터를 바로잡을 방법을 정했는가', NULL, '["설정을 고친 뒤 해당 기간을 다시 적재한다", "설정이 바뀐 날짜부터 영향을 받았을 범위를 적는다"]', 25),
    ('JUDGE', '재발 방지 방법을 제안했는가', NULL, '["설정 변경 뒤 원천과 대조하는 절차가 지켜지지 않은 점을 짚는다", "일별 건수 대조를 자동으로 하는 방법을 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '신규 가입자 7일 잔존율 지표 검증 보고',
    '■ 상황
월 가입자 2,000명 안팎인 직원 48명 규모의 가계부 앱 회사입니다. 지난달 가입 화면을 바꾼 뒤 7일 잔존율이 크게 올랐다는 지표 화면 수치를 두고 제품팀과 데이터팀의 의견이 갈렸습니다. 데이터팀이 수치를 다시 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 5월 가입자 집단 집계
[5월 1주 가입자 집단, 데이터 창고 추출]

항목 | 값
가입자 수 | 2,400
가입 당일 앱을 다시 연 사람 | 2,000
가입 7일째에 앱을 연 사람 | 840

■ 자료 2. 지표 화면 계산 쿼리
-- dashboard/retention_d7.sql (2026-05-06 수정)
SELECT
  COUNT(DISTINCT d7.user_id) * 100.0
    / COUNT(DISTINCT d0.user_id) AS retention_d7
FROM first_day_active d0
LEFT JOIN day7_active d7 ON d0.user_id = d7.user_id;
-- first_day_active: 가입 당일 앱을 다시 연 사람

■ 자료 3. 지표 정의서
[핵심 지표 정의서]

- 7일 잔존율: 가입 7일째에 앱을 연 사람 수를 그 주 가입자 수로 나눈 비율
- 분모는 가입자 전체이며 가입 당일 활동 여부와 상관없습니다.
- 지표 화면의 쿼리를 바꿀 때는 정의서를 함께 고칩니다.

■ 자료 4. 제품팀 주간 보고
[5월 2주 제품팀 주간 보고]

- 가입 화면 개편 뒤 7일 잔존율이 42%로 올랐습니다.
- 개편 전 4주 평균은 34%였습니다.
- 개편 효과가 확인되어 다른 화면에도 같은 방식을 적용할 예정입니다.',
    '자료를 검토해 지표 화면의 7일 잔존율이 정의에 맞게 계산되었는지 확인하고, 개편 효과를 어떻게 다시 판단해야 하는지 보고서로 작성하세요.',
    '- 쿼리의 분모가 가입자 전체가 아니라 가입 당일 앱을 다시 연 사람이라 비율이 높게 나옵니다. (자료: "/ COUNT(DISTINCT d0.user_id) AS retention_d7")
- 보고된 비율은 바뀐 쿼리로 계산한 값이라 개편 전 평균과 같은 기준으로 견줄 수 없습니다. (자료: "- 가입 화면 개편 뒤 7일 잔존율이 42%로 올랐습니다.")',
    '840 / 2,000 = 42%
840 / 2,400 = 35%
840 / 2,400 != 42%
2,400 - 2,000 = 400',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '신규 가입자 7일 잔존율 지표 검증 보고')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '가입자 집단 집계에서 가입 7일째에 앱을 연 사람 수를 찾았는가', '840', NULL, 15),
    ('FIND', '가입자 집단 집계에서 그 주 가입자 수를 찾았는가', '2,400', NULL, 15),
    ('JUDGE', '지표가 정의에 맞게 계산되었는지 확인했는가', NULL, '["정의서의 분모와 쿼리의 분모를 나란히 인용한다", "정의대로 계산한 잔존율을 구한다", "지표 화면의 값이 어떤 분모로 나온 것인지 보인다"]', 30),
    ('JUDGE', '개편 효과를 다시 판단했는가', NULL, '["정의대로 계산한 값을 개편 전 평균과 견준다", "효과가 보고된 것보다 작다는 점을 적는다"]', 20),
    ('JUDGE', '후속 조치를 제안했는가', NULL, '["쿼리를 정의에 맞게 되돌리거나 정의서를 고치는 안을 낸다", "다른 화면 적용 결정을 다시 보자고 제안한다", "쿼리 변경 때 확인 절차를 둔다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 데이터 / 고급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '구독 해지 예측 모델의 시험과 실제 성과 차이 조사',
    '■ 상황
구독자 70만 명인 직원 95명 규모의 음악 감상 서비스 회사입니다. 해지할 구독자를 미리 맞히는 모델이 시험에서는 매우 높은 정확도를 보였는데, 실제로 적용한 첫 달에는 거의 맞히지 못했습니다. 데이터팀이 학습 자료의 구성을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 모델 시험 결과와 실제 적용 결과
[해지 예측 모델 성과]

구분 | 해지할 것으로 예측한 수 | 이 중 실제 해지한 수
시험(지난 자료) | 10,000 | 9,600
실제 적용(5월) | 10,000 | 2,300

■ 자료 2. 학습 자료 열 목록
[학습 자료에 쓴 열]

열 이름 | 뜻 | 값이 정해지는 때
play_minutes_30d | 최근 30일 감상 시간 | 예측 시점 전
plan_type | 요금제 | 예측 시점 전
support_contacts | 고객센터 문의 횟수 | 예측 시점 전
refund_requested | 환불 신청 여부 | 해지 처리 때
last_login_gap | 마지막 접속 뒤 지난 날 수 | 예측 시점 전

■ 자료 3. 열별 기여도 분석
[모델 열별 기여도]

열 이름 | 기여도
refund_requested | 78%
play_minutes_30d | 11%
last_login_gap | 6%
그 밖 | 5%

■ 자료 4. 예측 모델 개발 기준
[예측 모델 개발 기준]

- 예측 시점에 알 수 없는 값은 학습에 쓰지 않습니다.
- 시험과 실제 적용의 정밀도 차이가 15%포인트를 넘으면 자료 구성을 다시 점검합니다.
- 정밀도는 해지할 것으로 예측한 수 가운데 실제 해지한 수의 비율입니다.

■ 자료 5. 해지 방어 행사 결과
[5월 해지 방어 행사]

- 모델이 고른 10,000명에게 할인 쿠폰 발송
- 쿠폰 한 장 비용: 4,000원
- 쿠폰을 받은 사람 가운데 원래 해지할 사람이 아니었던 수: 7,700',
    '자료를 검토해 모델이 실제 적용에서 맞히지 못한 원인을 학습 자료의 구성으로 설명하고, 낭비된 비용과 모델을 어떻게 다시 만들지 기술 보고서로 작성하세요.',
    '- 해지 처리 때에야 정해지는 값이 학습에 들어가 있어 예측 시점에는 쓸 수 없는 정보입니다. (자료: "refund_requested | 환불 신청 여부 | 해지 처리 때")
- 모델이 예측의 대부분을 그 열에 기대고 있습니다. (자료: "refund_requested | 78%")
- 실제 적용의 정밀도가 시험보다 70%포인트 넘게 낮습니다. (자료: "실제 적용(5월) | 10,000 | 2,300")',
    '9,600 / 10,000 = 96%
2,300 / 10,000 = 23%
10,000 - 2,300 = 7,700
7,700 * 4,000 = 30,800,000',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '구독 해지 예측 모델의 시험과 실제 성과 차이 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '성과 자료에서 실제 적용 때 예측한 사람 가운데 실제 해지한 수를 찾았는가', '2,300', NULL, 15),
    ('FIND', '기여도 분석에서 환불 신청 여부 열의 기여도를 찾았는가', '78', NULL, 10),
    ('JUDGE', '맞히지 못한 원인을 학습 자료의 구성으로 설명했는가', NULL, '["환불 신청 여부가 해지 처리 때 정해지는 값이라는 점을 열 목록으로 보인다", "그 열의 기여도가 가장 크다는 점을 든다", "개발 기준의 규칙과 견준다"]', 25),
    ('JUDGE', '시험과 실제 적용의 차이를 계산했는가', NULL, '["두 경우의 정밀도를 각각 계산한다", "차이가 점검 기준을 넘는다는 점을 보인다"]', 20),
    ('JUDGE', '낭비된 비용을 계산했는가', NULL, '["원래 해지할 사람이 아니었던 수에 쿠폰 비용을 곱한다", "행사의 효과를 다시 판단해야 한다고 적는다"]', 15),
    ('JUDGE', '모델을 어떻게 다시 만들지 제안했는가', NULL, '["예측 시점에 알 수 없는 열을 빼고 다시 학습한다", "시험을 실제 적용과 같은 시점 기준으로 한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '이상 거래 탐지 규칙 변경 결과 검증',
    '■ 상황
하루 결제 55만 건을 처리하는 직원 121명 규모의 간편 결제 회사입니다. 지난달 이상 거래 탐지 규칙을 바꾼 뒤 고객 문의 응대량은 줄었는데, 이번 달 부정 결제 환불 금액이 세 배로 늘었습니다. 데이터팀이 규칙 변경 전후의 수치를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 탐지 규칙 변경 전후 성능
[이상 거래 탐지 성능, 표본 검증 자료 기준]

항목 | 변경 전 | 변경 후
검증 자료의 부정 거래 수 | 2,000 | 2,000
탐지한 부정 거래 수 | 1,800 | 1,100
정상인데 막은 거래 수 | 9,000 | 1,500

■ 자료 2. 규칙 변경 결과 보고
[탐지 규칙 변경 결과 보고, 2026-05-15]

- 정상 거래를 잘못 막는 일이 크게 줄었습니다.
- 정확도: 97%에서 99%로 올랐습니다.
- 고객 문의가 줄어 변경은 성공으로 봅니다.

■ 자료 3. 부정 결제 환불 집계
[부정 결제 환불 집계]

월 | 환불 건수 | 환불 금액(원)
4월 | 410 | 61,500,000
6월 | 1,230 | 184,500,000

■ 자료 4. 탐지 운영 기준
[이상 거래 탐지 운영 기준]

- 부정 거래 탐지율은 85% 이상을 유지합니다.
- 탐지율은 탐지한 부정 거래 수를 전체 부정 거래 수로 나눈 비율입니다.
- 규칙을 바꿀 때는 탐지율과 잘못 막은 비율을 함께 보고합니다.

■ 자료 5. 검증 자료 구성
[검증 자료 구성]

- 전체 거래 수: 300,000
- 이 가운데 부정 거래: 2,000
- 정확도는 전체 거래 가운데 맞게 판정한 거래의 비율입니다.',
    '자료를 검토해 변경 결과 보고의 평가가 운영 기준에 맞는지 확인하고, 탐지 누락의 규모와 환불 증가의 관계, 규칙을 어떻게 조정할지 기술 보고서로 작성하세요.',
    '- 변경 뒤 탐지율이 기준 아래로 떨어졌습니다. (자료: "탐지한 부정 거래 수 | 1,800 | 1,100")
- 부정 거래가 전체의 1%도 안 되어 정확도는 탐지 누락을 드러내지 못합니다. (자료: "- 정확도: 97%에서 99%로 올랐습니다.")
- 규칙 변경 뒤 부정 결제 환불 건수와 금액이 세 배가 되었습니다. (자료: "6월 | 1,230 | 184,500,000")',
    '1,800 / 2,000 = 90%
1,100 / 2,000 = 55%
1,100 / 2,000 < 85%
2,000 - 1,100 = 900
1,230 / 410 = 3
184,500,000 - 61,500,000 = 123,000,000',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '이상 거래 탐지 규칙 변경 결과 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '성능 자료에서 변경 뒤 탐지한 부정 거래 수를 찾았는가', '1,100', NULL, 15),
    ('FIND', '환불 집계에서 6월 환불 금액을 찾았는가', '184,500,000', NULL, 10),
    ('JUDGE', '결과 보고의 평가가 기준에 맞는지 확인했는가', NULL, '["변경 전후의 탐지율을 계산한다", "변경 뒤 탐지율이 운영 기준에 못 미친다는 점을 보인다", "보고가 탐지율을 빼고 정확도만 든 점을 짚는다"]', 25),
    ('JUDGE', '정확도가 높게 나온 이유를 설명했는가', NULL, '["검증 자료에서 부정 거래가 차지하는 몫이 매우 작다는 점을 든다", "놓친 부정 거래 수를 계산한다"]', 15),
    ('JUDGE', '탐지 누락과 환불 증가의 관계를 보였는가', NULL, '["규칙 변경 전후의 환불 건수와 금액을 견준다", "늘어난 환불 금액을 계산한다"]', 20),
    ('JUDGE', '규칙을 어떻게 조정할지 제안했는가', NULL, '["탐지율 기준을 지키는 범위에서 잘못 막는 거래를 줄이는 방향을 적는다", "변경 보고에 탐지율과 잘못 막은 비율을 함께 싣게 한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '광고 문자 발송용 고객 추출 범위 점검',
    '■ 상황
회원 80만 명인 직원 108명 규모의 가전 대여 회사입니다. 광고 수신에 동의하지 않았는데 광고 문자를 받았다는 민원이 지난주에 18건 들어왔습니다. 데이터팀이 마케팅팀에 넘긴 고객 추출 파일을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 고객 추출 요청서
[고객 추출 요청서, 2026-06-01]

요청 부서: 마케팅팀
목적: 여름 행사 광고 문자 발송
대상: 최근 1년 안에 대여한 고객 가운데 광고 수신에 동의한 고객
예상 건수: 210,000

■ 자료 2. 추출 쿼리
-- extract/summer_campaign.sql (2026-06-02 실행)
SELECT c.customer_id, c.phone
FROM customers c
JOIN rentals r ON r.customer_id = c.customer_id
WHERE r.rented_at >= ''2025-06-01''
GROUP BY c.customer_id, c.phone;

■ 자료 3. 추출 결과와 동의 현황
[추출 결과 점검, 2026-06-10]

항목 | 값
추출 파일의 고객 수 | 265,000
이 중 광고 수신에 동의한 고객 수 | 210,000
이 중 동의하지 않은 고객 수 | 55,000

■ 자료 4. 추출 작업 완료 보고
[추출 작업 완료 보고, 2026-06-02]

- 요청서의 조건대로 추출했습니다.
- 건수 확인: 요청서의 예상 건수와 비슷함
- 검토자: 없음

■ 자료 5. 개인정보 활용 기준
[개인정보 활용 기준]

- 광고 발송에는 수신에 동의한 고객의 정보만 씁니다.
- 추출 쿼리는 작성자 아닌 사람이 한 번 더 검토합니다.
- 추출 건수가 예상과 10% 넘게 다르면 넘기기 전에 원인을 확인합니다.',
    '자료를 검토해 동의하지 않은 고객에게 문자가 간 원인을 숫자로 설명하고, 지금 해야 할 조치와 추출 절차의 개선안을 기술 보고서로 작성하세요.',
    '- 쿼리에 대여 기간 조건만 있고 광고 수신 동의 조건이 없습니다. (자료: "WHERE r.rented_at >= ''2025-06-01''")
- 추출된 고객 수가 요청서의 예상 건수보다 많고 그 차이가 동의하지 않은 고객 수와 같습니다. (자료: "추출 파일의 고객 수 | 265,000")
- 예상보다 4분의 1 넘게 많은데도 비슷하다고 보고 넘겼습니다. (자료: "- 건수 확인: 요청서의 예상 건수와 비슷함")',
    '210,000 + 55,000 = 265,000
265,000 - 210,000 = 55,000
265,000 != 210,000
55,000 / 210,000 > 10%',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '광고 문자 발송용 고객 추출 범위 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '점검 자료에서 추출 파일의 고객 수를 찾았는가', '265,000', NULL, 15),
    ('FIND', '점검 자료에서 동의하지 않은 고객 수를 찾았는가', '55,000', NULL, 15),
    ('JUDGE', '문자가 잘못 간 원인을 숫자로 설명했는가', NULL, '["추출 파일의 고객 수와 요청서의 예상 건수를 견준다", "그 차이가 동의하지 않은 고객 수와 같다는 점을 보인다", "쿼리에 동의 조건이 없다는 점을 든다"]', 25),
    ('JUDGE', '완료 보고의 문제를 짚었는가', NULL, '["예상 건수와의 차이를 비율로 계산해 기준을 넘는다는 점을 보인다", "검토자가 없었다는 점을 기준과 견준다"]', 15),
    ('JUDGE', '지금 해야 할 조치를 정했는가', NULL, '["동의하지 않은 고객에게 더는 발송되지 않게 파일을 회수한다", "문자를 받은 미동의 고객에 대한 대응을 적는다", "개인정보 담당 부서에 알린다"]', 20),
    ('JUDGE', '추출 절차의 개선안을 냈는가', NULL, '["쿼리 검토를 반드시 거치게 한다", "동의 조건을 빠뜨리지 않게 하는 공통 장치를 제안한다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '주간 수요 예측 정확도 보고의 계산 방식 검토',
    '■ 상황
매장 60곳에 식재료를 공급하는 직원 92명 규모의 식자재 유통 회사입니다. 수요 예측 모델의 오차가 없다는 보고가 올라왔는데, 같은 기간 매장에서는 품절과 폐기가 번갈아 생겼다는 불만이 나왔습니다. 데이터팀이 보고의 계산 방식을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 5월 주별 예측과 실제 출고량
[5월 주별 예측과 실제, 단위: 상자]

주 | 예측 출고량 | 실제 출고량
1주 | 1,000 | 800
2주 | 1,300 | 1,500
3주 | 900 | 900
4주 | 800 | 800

■ 자료 2. 5월 예측 정확도 보고
[5월 수요 예측 정확도 보고]

- 5월 예측 합계와 실제 합계가 같아 오차가 없습니다.
- 모델을 그대로 유지합니다.
- 품절과 폐기는 매장 운영 문제로 봅니다.

■ 자료 3. 예측 정확도 평가 기준
[예측 정확도 평가 기준]

- 오차율은 주별 예측과 실제의 차이를 크기만 더한 값을 실제 합계로 나눈 비율입니다.
- 많이 예측한 주와 적게 예측한 주를 서로 상쇄하지 않습니다.
- 오차율이 8%를 넘으면 모델을 다시 점검합니다.

■ 자료 4. 매장 품절과 폐기 기록
[5월 매장 품절과 폐기 기록]

주 | 폐기 상자 수 | 품절 신고 건수
1주 | 190 | 0
2주 | 0 | 340
3주 | 12 | 3
4주 | 9 | 2

■ 자료 5. 2주 차 행사 일정
[5월 행사 일정]

- 2주 차에 가정의 달 할인 행사를 진행했습니다.
- 행사 일정은 4월 말에 확정되었습니다.
- 예측 모델에는 행사 일정이 입력되지 않습니다.',
    '자료를 검토해 정확도 보고의 계산이 평가 기준에 맞는지 확인하고, 품절과 폐기의 원인에 대한 판단과 모델 개선 방향을 기술 보고서로 작성하세요.',
    '- 많이 예측한 주와 적게 예측한 주가 서로 상쇄되어 합계만 같을 뿐 주별로는 오차가 큽니다. (자료: "- 5월 예측 합계와 실제 합계가 같아 오차가 없습니다.")
- 적게 예측한 2주 차에 품절 신고가 몰렸습니다. (자료: "2주 | 0 | 340")
- 행사가 있던 주의 수요를 모델이 알 수 없어 적게 예측했습니다. (자료: "- 예측 모델에는 행사 일정이 입력되지 않습니다.")',
    '1,000 + 1,300 + 900 + 800 = 4,000
800 + 1,500 + 900 + 800 = 4,000
(1,000 - 800) + (1,500 - 1,300) = 400
400 / 4,000 = 10%
400 / 4,000 > 8%',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '주간 수요 예측 정확도 보고의 계산 방식 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '주별 집계에서 2주 차 실제 출고량을 찾았는가', '1,500', NULL, 15),
    ('FIND', '품절과 폐기 기록에서 2주 차 품절 신고 건수를 찾았는가', '340', NULL, 15),
    ('JUDGE', '보고의 계산이 평가 기준에 맞는지 확인했는가', NULL, '["합계가 같다는 보고의 계산을 직접 확인한다", "기준대로 주별 차이의 크기를 더해 오차율을 계산한다", "오차율이 점검 기준을 넘는다는 점을 보인다"]', 25),
    ('JUDGE', '품절과 폐기의 원인을 판단했는가', NULL, '["많이 예측한 주에 폐기가 많았다는 점을 기록으로 보인다", "적게 예측한 주에 품절 신고가 몰렸다는 점을 보인다", "매장 운영 문제라는 보고의 해석을 다시 판단한다"]', 20),
    ('JUDGE', '모델 개선 방향을 제안했는가', NULL, '["행사 일정을 예측에 반영하는 방법을 제안한다", "개선 뒤 확인할 오차율 기준을 적는다"]', 15),
    ('JUDGE', '보고 방식의 개선안을 냈는가', NULL, '["주별 오차를 함께 보고하게 한다", "합계만으로 판단하지 않도록 기준을 보고서에 적는다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '경영 지표 화면의 월 매출 과대 집계 원인 분석',
    '■ 상황
월 주문 12,000건 규모의 가구를 파는 직원 78명 규모의 온라인 가구 회사입니다. 5월 경영 지표 화면의 매출이 회계팀 장부보다 수천만 원 많다는 지적이 나왔습니다. 데이터팀은 지난달 배송 정보를 지표에 붙인 작업을 의심하고 아래 자료를 모았습니다.

■ 자료 1. 회계팀 5월 매출 장부 요약
[5월 매출 장부 요약, 회계팀]

항목 | 값
주문 수 | 12,400
매출(원) | 868,000,000

■ 자료 2. 경영 지표 화면 5월 수치
[경영 지표 화면, 2026-06-02 조회]

항목 | 값
매출(원) | 931,000,000
주문 수 | 12,400
출고 건수 | 13,300

■ 자료 3. 지표 계산 쿼리
-- dashboard/monthly_sales.sql (2026-05-15 수정)
SELECT
  COUNT(DISTINCT o.order_id) AS orders,
  COUNT(s.shipment_id) AS shipments,
  SUM(o.amount) AS sales
FROM orders o
JOIN shipments s ON o.order_id = s.order_id
WHERE o.order_month = ''2026-05'';

■ 자료 4. 배송 운영 현황
[5월 배송 운영 현황, 물류팀]

- 부피가 큰 주문은 두 번에 나누어 출고합니다.
- 5월에 나누어 출고한 주문은 900건입니다.
- 나누어 출고한 주문의 평균 주문 금액은 70,000원입니다.

■ 자료 5. 5월 15일 변경 요청서
[지표 변경 요청서]

요청: 경영 지표 화면에 출고 건수를 추가
작업: 매출 쿼리에 배송 표를 붙여 한 번에 계산
검증: 주문 수가 이전과 같아 문제없음으로 판단',
    '자료를 검토해 지표 화면의 매출이 장부보다 많은 원인을 숫자로 설명하고, 쿼리를 어떻게 고칠지와 검증 절차의 개선안을 기술 보고서로 작성하세요.',
    '- 주문과 출고를 붙이면서 두 번에 나누어 출고한 주문의 금액이 두 번 더해집니다. (자료: "JOIN shipments s ON o.order_id = s.order_id")
- 나누어 출고한 주문 수에 평균 금액을 곱하면 지표 화면과 장부의 매출 차이와 같습니다. (자료: "- 5월에 나누어 출고한 주문은 900건입니다.")
- 주문 수는 중복을 빼고 세어서 그대로였을 뿐 매출 합계는 검증하지 않았습니다. (자료: "검증: 주문 수가 이전과 같아 문제없음으로 판단")',
    '931,000,000 - 868,000,000 = 63,000,000
900 * 70,000 = 63,000,000
12,400 + 900 = 13,300
931,000,000 != 868,000,000',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '경영 지표 화면의 월 매출 과대 집계 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '경영 지표 화면에 표시된 5월 매출을 찾았는가', '931,000,000', NULL, 15),
    ('FIND', '물류팀 현황에서 나누어 출고한 주문 수를 찾았는가', '900', NULL, 15),
    ('JUDGE', '매출이 많게 나온 원인을 숫자로 설명했는가', NULL, '["지표 화면과 장부의 매출 차이를 계산한다", "나누어 출고한 주문 수와 평균 금액을 곱해 그 차이와 견준다", "쿼리에서 주문과 출고를 붙이는 부분을 원인으로 든다"]', 25),
    ('JUDGE', '출고 건수 수치로 설명을 뒷받침했는가', NULL, '["주문 수에 나누어 출고한 주문 수를 더하면 출고 건수가 된다는 점을 보인다", "주문 수가 그대로였던 이유를 설명한다"]', 15),
    ('JUDGE', '쿼리를 어떻게 고칠지 제안했는가', NULL, '["매출은 주문 표에서만 더하고 출고 건수는 따로 세는 방법을 적는다", "고친 뒤 장부와 대조할 값을 정한다"]', 15),
    ('JUDGE', '검증 절차의 개선안을 냈는가', NULL, '["변경 때 매출 합계도 이전 값과 견주는 항목을 넣는다", "회계팀 장부와 정기적으로 대조하는 절차를 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '결제 화면 실험 결과의 신뢰성 검토',
    '■ 상황
월 결제 30만 건을 처리하는 직원 95명 규모의 음식 배달 앱 회사입니다. 결제 화면 단추 문구를 바꾸는 실험에서 새 문구의 전환율이 높게 나와 제품팀이 전면 적용을 준비하고 있습니다. 데이터팀이 적용 전에 실험 결과를 검토하려고 아래 자료를 모았습니다.

■ 자료 1. 실험 결과 집계
[결제 문구 실험 결과, 2026-06-01 ~ 2026-06-14]

집단 | 방문 수 | 결제 완료 수
기존 문구 | 50,400 | 1,512
새 문구 | 41,600 | 1,456

■ 자료 2. 실험 설정
# experiment/checkout-copy.yml
split:
  control: 50
  treatment: 50
unit: user_id
filters:
  control: []
  treatment: [exclude_suspected_bot]

■ 자료 3. 이상 방문 걸러내기 기록
[exclude_suspected_bot 적용 기록, 실험 기간]

대상 집단 | 걸러낸 방문 수
새 문구 | 8,800
기존 문구 | 적용 안 함

걸러내는 기준: 결제 화면에 3초 미만 머문 방문

■ 자료 4. 제품팀 결과 보고
[결제 문구 실험 결과 보고]

- 새 문구 전환율 3.5%, 기존 문구 전환율 3.0%
- 새 문구가 0.5%포인트 높아 전면 적용을 제안합니다.
- 두 집단은 같은 비율로 나누었고 조건은 같았습니다.

■ 자료 5. 실험 운영 지침
[실험 운영 지침]

- 두 집단에는 같은 걸러내기 조건을 적용합니다.
- 집단별 방문 수가 설정한 비율과 다르면 결과를 쓰지 않고 원인을 먼저 찾습니다.
- 결과 보고에는 집단별 방문 수를 반드시 적습니다.',
    '자료를 검토해 실험 결과를 그대로 믿어도 되는지 판단하고, 전면 적용 여부에 대한 의견과 실험을 다시 한다면 고칠 점을 기술 보고서로 작성하세요.',
    '- 걸러내기 조건이 새 문구 집단에만 걸려 두 집단의 조건이 같지 않습니다. (자료: "treatment: [exclude_suspected_bot]")
- 새 문구 집단에서 걸러낸 방문 수를 더하면 기존 문구 집단의 방문 수와 같아집니다. (자료: "새 문구 | 8,800")
- 보고서의 설명이 실험 설정과 다릅니다. (자료: "- 두 집단은 같은 비율로 나누었고 조건은 같았습니다.")',
    '41,600 + 8,800 = 50,400
1,512 / 50,400 = 3%
1,456 / 41,600 = 3.5%
1,456 / 50,400 < 3%
50,400 != 41,600',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '결제 화면 실험 결과의 신뢰성 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '실험 결과 집계에서 새 문구 집단의 방문 수를 찾았는가', '41,600', NULL, 15),
    ('FIND', '걸러내기 기록에서 새 문구 집단의 걸러낸 방문 수를 찾았는가', '8,800', NULL, 15),
    ('JUDGE', '실험 결과를 믿어도 되는지 근거를 들어 판단했는가', NULL, '["두 집단의 방문 수가 설정한 비율과 다름을 짚는다", "걸러내기 조건이 한 집단에만 적용된 설정을 인용한다", "걸러낸 방문을 되돌려 놓고 전환율을 다시 계산한다"]', 25),
    ('JUDGE', '제품팀 보고의 설명을 자료와 견주었는가', NULL, '["조건이 같았다는 설명이 설정과 다름을 지적한다", "운영 지침에서 이 경우 결과를 쓰지 않는다는 항목을 든다"]', 15),
    ('JUDGE', '전면 적용 여부에 대한 의견을 냈는가', NULL, '["지금 결과로는 적용을 미루자는 판단과 이유를 적는다", "제품팀에 설명할 핵심 숫자를 고른다"]', 15),
    ('JUDGE', '실험을 다시 한다면 고칠 점을 적었는가', NULL, '["두 집단에 같은 걸러내기 조건을 건다", "집단별 방문 수 비율을 먼저 확인하는 절차를 둔다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '데이터 레이크 원장 로그와 리포트 수치 불일치',
    '■ 상황
직원 62명이 일하는 커머스 데이터 분석 회사입니다. 사내 리포트의 활성 사용자 지표가 팀마다 다르게 나와, 마케팅팀과 상품팀이 같은 날짜 수치를 다르게 쓰고 있습니다. 데이터엔지니어링팀이 원인을 파악하려고 아래 자료를 모았습니다.

■ 자료 1. 집계 작업 실행 로그
[2026-04-13 05:00 실행분]
job=dau_daily_batch
started=2026-04-13 05:00:12
finished=2026-04-13 05:41:38
rows_read=4,820,117
rows_written=3,965,402
distinct_users=188,433
partition_date=2026-04-12

■ 자료 2. 리포트 집계 결과 표
[주간 리포트 초안, 상품팀 작성]

구분 | 4월 6일 | 4월 7일 | 4월 8일
활성 사용자 | 192,507 | 188,433 | 195,220
세션 수 | 611,842 | 597,301 | 623,884
신규 사용자 | 24,905 | 23,761 | 25,438

■ 자료 3. 집계 설정 파일
# analytics/daily.yml
source:
  table: events_raw
  partition_column: event_date
dedup:
  key: user_id
  window_hours: 24
output:
  table: mart_daily_active_users

■ 자료 4. 데이터엔지니어링 회의록
일시: 2026-04-13 11:00
참석: 데이터엔지니어링팀 3명, 상품팀 1명

- 어제 배치 작업이 41분 걸렸다고 전했습니다.
- 상품팀 리포트의 활성 사용자 수치는 4월 6일과 4월 8일에만 맞고, 4월 7일 수치는 다른 집계 기준이 섞인 것으로 보입니다.
- 원본 이벤트 테이블과 마트 테이블의 행 수를 비교해 보자는 의견이 나왔습니다.',
    '자료를 검토해 활성 사용자 지표가 팀마다 다르게 나오는 원인을 정리하고, 오늘 취할 조치와 지표 기준을 통일하는 방법을 우선순위를 붙여 보고서로 제출하세요.',
    '- 읽은 행과 쓴 행 수가 달라 중복 제거나 필터에서 일부 행이 빠졌을 수 있음을 보여줍니다. (자료: "rows_read=4,820,117")',
    '4,820,117 - 3,965,402 = 854,715
192,507 + 188,433 + 195,220 != 611,842',
    120, 68
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '데이터 레이크 원장 로그와 리포트 수치 불일치')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '집계 설정에서 중복 제거 기준을 확인해 그 값을 찾았는가', '24', NULL, 20),
    ('FIND', '배치 작업이 쓴 행 수를 로그에서 찾았는가', '3,965,402', NULL, 20),
    ('JUDGE', '수치 차이의 원인을 자료 근거로 설명했는가', NULL, '["읽은 행 수와 쓴 행 수의 차이를 계산해 제시한다", "중복 제거 기준과 집계 설정 값을 함께 인용한다"]', 25),
    ('JUDGE', '지표 기준을 통일할 방법을 제안했는가', NULL, '["활성 사용자 정의(세션 수, 시간 창)를 하나의 기준으로 정하자고 제안한다", "mart 테이블과 원본 테이블의 행 수를 비교하는 절차를 적는다"]', 20),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["배치 재실행이나 검증 절차를 먼저 할 일로 제시한다", "재발 확인 시점을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '실험 그룹별 노출 인원 불균형과 전환율 지표 검증',
    '■ 상황
직원 62명이 일하는 모바일 커머스 회사로, 앱 화면과 광고 문구를 바꿀 때 실험 플랫폼으로 검증합니다. 지난주 종료된 추천 상품 정렬 실험에서 B 그룹의 전환율이 A 그룹보다 높게 집계되어 전사 회의에서 보고되었습니다. 그러나 실험 참가 인원을 다시 세어 보니 그룹별 노출 기록이 설정한 배분 비율과 맞지 않는 날이 있어, 데이터팀이 원인을 확인해 달라고 요청받았습니다. 데이터팀이 아래 자료를 모았습니다.

■ 자료 1. 실험 설정 파일
# experiment-service/config/ab-test.yml (2026-03-14 배포)
experiments:
  - id: rec_2026_03
    name: 추천상품 정렬 실험
    unit: user_id
    split: 50 | 50 | 50 | 50
    traffic_start: 2026-03-15 09:30:00
    target_metric: order_conversion_rate
    guardrail_metric: total_revenue_per_user

■ 자료 2. 실험 플랫폼 노출 로그
[2026-03-15 실험 플랫폼 집계]

그룹 | 노출 인원(명) | 전환 수(건)
A | 52,000 | 3,120
B | 48,000 | 3,120
합계 | 100,000 | 6,240

■ 자료 3. 데이터 파이프라인 실행 로그
[2026-03-15 09:30:12] INFO ab-sdk init version=2.4.1 mode=server-side
[2026-03-15 09:30:12] INFO ab-sdk bucketing hash=salt=rec_2026_03 units=100000
[2026-03-15 09:47:33] WARN ab-sdk cache.stale group=B ttl=600s
[2026-03-15 12:04:09] INFO ab-sdk snapshot group=A users=52,000 conversions=3,120
[2026-03-15 12:04:09] INFO ab-sdk snapshot group=B users=48,000 conversions=3,120

■ 자료 4. 실험 결과 보고 메일
보낸 사람: 실험 플랫폼 담당 김*한
받는 사람: 데이터팀
제목: 3월 2주 추천 정렬 실험 결과 초안

안녕하세요, 데이터팀입니다.
3월 15일 종료된 추천상품 정렬 실험 결과를 정리해 보냈습니다.
A 그룹 전환율 6.00%, B 그룹 전환율 6.50%로 B 그룹이 0.50%p 높게 나타났습니다.
전환 수는 두 그룹 모두 3,120건으로 집계되었습니다.
노출 인원은 A 52,000명, B 48,000명으로 기록되어 있습니다.
세부 원인은 데이터팀 검토가 필요해 보입니다.',
    '자료를 검토해 실험 결과의 신뢰성을 판단하고, 오늘 할 조치와 재발 방지 계획을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 설정 파일에 배분 비율이 네 칸으로 적혀 있어 실제 실험 설계 의도를 확인해야 합니다. (자료: "split: 50 | 50 | 50 | 50")
- 두 그룹의 전환 수는 같은데 노출 인원만 달라 전환율 차이가 만든 것일 수 있음을 보여줍니다. (자료: "A | 52,000 | 3,120")',
    '52,000 + 48,000 = 100,000
3,120 + 3,120 = 6,240
52,000 != 48,000
3,120 / 52,000 * 100 = 6
3,120 / 48,000 * 100 = 6.5',
    120, 65
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '실험 그룹별 노출 인원 불균형과 전환율 지표 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '실험 플랫폼 집계에서 B 그룹의 노출 인원을 찾았는가', '48,000', NULL, 25),
    ('FIND', '실험 설정에서 배분 비율을 어떻게 적었는지 확인했는가', '50', NULL, 15),
    ('JUDGE', '전환율 차이가 우연일 수 있다는 근거를 자료에서 찾았는가', NULL, '["두 그룹의 전환 수가 같다는 점을 지적한다", "노출 인원 차이를 함께 인용해 비율을 다시 계산한다"]', 25),
    ('JUDGE', '집계 수치의 신뢰성을 판단하는 기준을 세웠는가', NULL, '["설정된 배분 비율과 실제 노출 인원을 비교한다", "차이가 통계적으로 우연인지 확인할 기준을 제시한다"]', 20),
    ('JUDGE', '오늘 할 조치와 재발 방지 계획을 제시했는가', NULL, '["노출 인원이 어긋난 원인을 확인할 점검 항목을 적는다", "실험 결과를 다시 검증할 시점이나 절차를 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '신규 가입 채널별 첫 구매 전환율 급락 원인 분석',
    '■ 상황
직원 42명이 일하는 구독형 생활용품 커머스 회사입니다. 지난주부터 신규 가입 채널별 첫 구매 전환율이 크게 떨어졌다는 판매팀 문의가 들어왔습니다. 데이터팀이 원인을 찾기 위해 아래 자료를 모았습니다.

■ 자료 1. 채널별 신규 가입 및 첫 구매 집계표
[3월 1주~2주 채널별 신규 가입 및 첫 구매 집계, 데이터팀 작성]

기간 | 채널 | 신규 가입(명) | 첫 구매(건) | 전환율(%)
3월 1주 | 검색 광고 | 4,820 | 617 | 12.8
3월 1주 | 소셜 광고 | 3,940 | 502 | 12.7
3월 1주 | 파트너스 | 1,260 | 98 | 7.8
3월 2주 | 검색 광고 | 4,650 | 401 | 8.6
3월 2주 | 소셜 광고 | 4,310 | 356 | 8.3
3월 2주 | 파트너스 | 1,405 | 87 | 6.2
합계 | 전체 | 20,385 | 2,061 | 10.1

■ 자료 2. 전환 추적 이벤트 로그
2026-03-09 14:22:31 INFO track event=signup_complete user_id=u_8842 channel=social_ads
2026-03-09 14:25:07 INFO track event=first_purchase user_id=u_8842 channel=social_ads amount=32000
2026-03-15 09:41:18 WARN track event=first_purchase user_id=u_9317 channel=search_ads amount=0
2026-03-15 09:41:18 WARN track event=first_purchase user_id=u_9325 channel=search_ads amount=0
2026-03-15 10:02:44 INFO track event=first_purchase user_id=u_9361 channel=search_ads amount=27500

■ 자료 3. 데이터 파이프라인 점검 메일
보낸 사람: 데이터팀 정하늘
받는 사람: 판매기획팀
제목: 3월 2주 전환 지표 집계 기준 안내

안녕하세요, 데이터팀입니다.
3월 2주 전환율은 분모에 신규 가입 수를 그대로 사용했습니다.
다만 3월 15일 이후 가입 건은 첫 구매 이벤트가 수집 시작 시점(3월 9일) 이전 가입자를 포함하지 않아 분모에서 누락되었습니다.
집계 파이프라인의 중복 제거 기준은 user_id 기준 24시간 창으로 운영합니다.
수치는 판매기획팀 확인 후 다시 안내드리겠습니다.

■ 자료 4. 전환 추적 설정 파일
# tracking-service/config.yml (3월 8일 배포본)
tracking:
  dedup-window-hours: 24
  channel-attribute-source: utm_source
  purchase-event-name: first_purchase
  exclude-test-users: true',
    '자료를 검토해 전환율이 떨어진 원인을 자료에 적힌 근거로 정리하고, 오늘 확인해야 할 항목과 개선안을 우선순위를 정해 판매기획팀 보고서로 제출하세요.',
    '- 분모에 들어간 가입자 수와 실제 신규 가입자가 달라 전환율이 잘못 계산되었음을 보여줍니다. (자료: "다만 3월 15일 이후 가입 건은 첫 구매 이벤트가 수집 시작 시점(3월 9일) 이전 가입자를 포함하지 않아 분모에서 누락되었습니다.")
- 중복 제거 창이 24시간이라 같은 가입자가 여러 번 카운트될 수 있는 기준을 보여줍니다. (자료: "dedup-window-hours: 24")',
    '4,820 + 3,940 + 1,260 = 10,020
4,650 + 4,310 + 1,405 = 10,365
10,020 + 10,365 = 20,385
617 + 502 + 98 = 1,217
401 + 356 + 87 = 844
1,217 + 844 = 2,061',
    120, 70
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '신규 가입 채널별 첫 구매 전환율 급락 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '집계표에서 3월 2주 검색 광고 채널의 첫 구매 건수를 찾았는가', '401', NULL, 20),
    ('FIND', '집계표에 적힌 3월 1주 전체 전환율 값을 찾았는가', '12.8', NULL, 20),
    ('JUDGE', '전환율 하락 원인을 자료 근거로 설명했는가', NULL, '["분모에 사용된 신규 가입 수의 누락 가능성을 메일 문장으로 지적한다", "3월 1주와 2주의 채널별 전환율을 비교해 하락 폭을 수치로 제시한다", "중복 제거 기준이 지표에 미치는 영향을 함께 검토한다"]', 25),
    ('JUDGE', '오늘 확인해야 할 항목을 우선순위로 정리했는가', NULL, '["이벤트 로그에서 amount가 0인 첫 구매 이벤트를 먼저 확인한다고 적는다", "집계 파이프라인의 분모 계산 시점을 확인하는 방법을 제시한다"]', 20),
    ('JUDGE', '지표 개선안을 구체적으로 제안했는가', NULL, '["분모와 분자의 기간 기준을 맞추는 방법을 적는다", "수치 확인 담당 부서와 재집계 시점을 명시한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '캠페인 시간대별 전환 지표 급락 원인 분석 보고서 작성',
    '■ 상황
고객사 마케팅 데이터의 수집·적재를 대행하는 데이터 파이프라인 운영사입니다. 직원 32명이 수집, 적재, 재집계 작업을 나눠 맡고 있으며 이번 달부터 고객사에 제공하는 시간대별 전환 지표 수치가 흔들린다는 문의가 들어왔습니다. 특히 어제 진행한 하절이 캠페인 기간에 지표 변동이 커서 담당 팀이 아래 자료를 모았습니다.

■ 자료 1. 스트림 집계 시간대별 전환 이벤트 로그
[stream-agg] window=1h source=kafka:clickstream.conversion partition=0..7
2024-07-18 09:00:00 | window_close=09:59:59 | events=3412 | lag_ms=87
2024-07-18 10:00:00 | window_close=10:59:59 | events=5867 | lag_ms=93
2024-07-18 11:00:00 | window_close=11:59:59 | events=7240 | lag_ms=104
2024-07-18 12:00:00 | window_close=12:59:59 | events=6955 | lag_ms=118
2024-07-18 13:00:00 | window_close=13:59:59 | events=4318 | lag_ms=206
# total_events=27792
# consumer_lag_peak_ms=206

■ 자료 2. 배치 재집계 실행 결과
[batch-reagg] job=conversion_daily_reagg run_at=2024-07-18 14:07:33 target_date=2024-07-18
window_start | window_end | converted_events
09:00:00 | 09:59:59 | 3412
10:00:00 | 10:59:59 | 5867
11:00:00 | 11:59:59 | 7240
12:00:00 | 12:59:59 | 6955
13:00:00 | 13:59:59 | 2684
# total=26158
# note: late_arrival_buffer=90s

■ 자료 3. 운영팀 메일
발신: 데이터운영팀 lead
수신: 파이프라인 운영 전체
제목: [공유] 7월 캠페인 시간대별 전환 집계 기준 안내

안녕하세요. 데이터운영팀입니다.
어제 진행한 하절이 캠페인 기간의 시간대별 전환 수치가 고객사 대시보드와 사내 재집계 결과에서 다르게 보여 문의가 들어왔습니다.

지금까지 확인된 내용은 다음과 같습니다.
- 스트림 집계는 카프카 토픽 수신 시각 기준으로 1시간 창을 닫고 건수를 셉니다.
- 배치 재집계는 적재 완료 시각 기준으로 창을 닫기 때문에 늦게 도착한 이벤트는 다음 주기에 잡힙니다.
- 13시대 창에서 두 집계의 차이가 1,634건입니다.

재집계 작업은 매시 07분에 시작하도록 설정되어 있습니다. 오늘자 실행 로그는 첨부한 배치 결과와 같습니다.

확인 부탁드립니다.

■ 자료 4. 이벤트 스키마 정의서 발췌
# event_schema v2.3 (2024-06-02 개정)
event_name: conversion
required_fields:
  - user_id (string)
  - item_code (string)
  - campaign_id (string)
  - ts_local (timestamp, KST)
optional_fields:
  - device_type (string)
  - channel (string)
dedup_key: order_id + item_code
window_policy: close_on_window_end
late_arrival_allowed: true
output_metric: conversion_events (row count)

# 변경 이력
# v2.3 (2024-06-02): channel 필드 optional 처리
# v2.4 (미확정): device_type 기본값 추가 예정',
    '자료를 검토해 시간대별 전환 수치 차이의 원인을 자료에 적힌 근거로 정리하고, 오늘 당장 취할 조치와 재발 방지 작업을 우선순위로 정해 보고서 형식으로 제출하세요. 실제 회사나 기관 이름은 쓰지 않습니다.',
    '- 스트림 집계에서 13시대 전환 이벤트 건수로, 배치 재집계의 2684건과 비교해야 하는 기준값입니다. (자료: "13:00:00 | window_close=13:59:59 | events=4318")
- 배치 재집계에서 같은 시간대에 집계된 건수로, 스트림 집계와 1,634건 차이가 납니다. (자료: "13:00:00 | 13:59:59 | 2684")
- 배치 재집계가 늦게 도착한 이벤트를 어느 정도까지 허용하는지 나타내는 설정값으로, 마지막 시간대 건수가 적게 나온 이유를 판단할 근거입니다. (자료: "late_arrival_buffer=90s")
- 현재 적용 중인 스키마 버전과 개정 시점을 보여줍니다. 정의서에는 없는 v2.4가 언급될 수 있어 자료 간 버전 확인이 필요합니다. (자료: "v2.3 (2024-06-02): channel 필드 optional 처리")',
    '3412 + 5867 + 7240 + 6955 + 4318 = 27792
3412 + 5867 + 7240 + 6955 + 2684 = 26158
4318 - 2684 = 1634
27792 - 26158 = 1634',
    120, 65
  FROM tbl_field f
  WHERE f.field_name = '데이터'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '캠페인 시간대별 전환 지표 급락 원인 분석 보고서 작성')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '스트림 집계에서 13시대 전환 이벤트 건수', '4318', NULL, 20),
    ('FIND', '배치 재집계 결과에 적힌 13시대 전환 이벤트 건수', '2684', NULL, 20),
    ('JUDGE', '두 집계 방식의 창 닫는 기준 시각 차이(수신 시각과 적재 완료 시각)를 근거로 수치 차이를 설명했는가', NULL, '["스트림 집계가 카프카 수신 시각 기준으로 1시간 창을 닫는다는 점을 인용했다", "배치 재집계가 적재 완료 시각 기준으로 창을 닫아 늦게 도착한 이벤트가 다음 주기에 잡힌다는 점을 인용했다", "13시대 두 집계의 차이가 1,634건이라는 수치를 직접 계산해 제시했다"]', 20),
    ('JUDGE', '차이의 원인을 늦게 도착한 이벤트 처리 방식과 배치 재집계 실행 시각의 관계로 설명했는가', NULL, '["재집계 작업이 매시 07분에 시작한다는 설정을 근거로 마지막 시간대 데이터가 미완집계되었음을 지목했다", "late_arrival_buffer 값이 90초로 설정되어 있는 점을 인용했다"]', 15),
    ('JUDGE', '오늘 취할 조치와 재발 방지 작업을 우선순위로 정해 제시했는가', NULL, '["당장 취할 조치와 이후 재발 방지 작업을 구분해 적었다", "집계 기준을 통일하거나 마지막 시간대를 보정하는 방법 중 하나 이상을 구체적으로 제시했다", "고객사에 보낼 수치 정정과 재집계 재실행 같은 후속 절차를 포함했다"]', 15),
    ('JUDGE', '자료를 근거로만 판단하고 없는 수치를 만들어 내지 않았는가', NULL, '["인용한 모든 건수와 시각이 자료에 적힌 값과 일치한다", "자료에서 확인되지 않는 부분 separately 표기하거나 미확정 사항으로 두었다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== AI / 초급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '상품 추천 기능의 추천 대상 범위 점검',
    '■ 상황
직원 30명이 일하는 유아용품 온라인 쇼핑몰 회사입니다. 추천 상품 자리에 품절된 상품이 자주 보인다는 고객 문의가 이번 달에 24건 들어왔습니다. 추천 기능 담당자가 추천 모델에 넣는 상품 목록을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 추천 대상 상품 목록 집계
[추천 모델 입력 상품 목록, 2026-06-09 갱신]

항목 | 값
목록의 상품 수 | 8,400
이 중 판매 중인 상품 수 | 6,300
이 중 품절 상품 수 | 2,100

■ 자료 2. 추천 목록 갱신 설정
# recommend/catalog-sync.yml (2026-05-12 수정)
source: product-db
filter:
  status: [on_sale, sold_out]
schedule: daily

■ 자료 3. 추천 기능 운영 기준
[추천 기능 운영 기준]

- 추천 대상은 판매 중인 상품만으로 합니다.
- 추천 자리에 품절 상품이 보이는 비율은 1% 이하로 유지합니다.
- 상품 목록은 매일 갱신합니다.',
    '자료를 검토해 추천 자리에 품절 상품이 보이는 원인을 정리하고, 설정을 어떻게 고칠지 적은 글을 작성하세요.',
    '- 추천 목록을 만들 때 품절 상태의 상품도 함께 가져오도록 설정되어 있습니다. (자료: "status: [on_sale, sold_out]")
- 추천 대상 목록의 4분의 1이 품절 상품입니다. (자료: "이 중 품절 상품 수 | 2,100")',
    '6,300 + 2,100 = 8,400
2,100 / 8,400 = 25%
2,100 / 8,400 > 1%',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '상품 추천 기능의 추천 대상 범위 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '상품 목록 집계에서 품절 상품 수를 찾았는가', '2,100', NULL, 25),
    ('JUDGE', '품절 상품이 보이는 원인을 자료 근거로 설명했는가', NULL, '["목록 갱신 설정에 품절 상태가 들어 있다는 점을 든다", "목록에서 품절 상품이 차지하는 비율을 계산한다", "운영 기준과 견준다"]', 30),
    ('JUDGE', '설정을 어떻게 고칠지 정했는가', NULL, '["판매 중인 상품만 가져오게 설정을 고친다", "고친 뒤 목록의 품절 상품 수를 확인한다"]', 25),
    ('JUDGE', '남는 문제를 짚었는가', NULL, '["하루 한 번 갱신하는 사이에 품절되는 상품을 어떻게 다룰지 적는다", "추천 자리의 품절 비율을 살피는 방법을 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '자동 답변 도입 뒤 상담원 연결 비율 보고 확인',
    '■ 상황
직원 34명이 일하는 가전 수리 접수 서비스 회사입니다. 자동 답변을 도입한 뒤 상담원에게 넘어가는 문의가 절반으로 줄었다는 보고가 올라왔습니다. 상담원 충원 계획을 다시 짜려는 운영 담당자가 보고의 수치를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 자동 답변 처리 집계
[6월 1주 자동 답변 처리 집계]

항목 | 값
들어온 문의 수 | 5,000
자동 답변으로 끝난 문의 수 | 1,750
상담원에게 넘어간 문의 수 | 3,250

■ 자료 2. 자동 답변 도입 효과 보고
[자동 답변 도입 효과 보고]

- 상담원 연결 비율: 50%
- 도입 전 100%에서 절반으로 줄었습니다.
- 상담원 2명을 줄일 수 있습니다.

■ 자료 3. 상담 인력 산정 기준
[상담 인력 산정 기준]

- 상담원 한 명은 한 주에 문의 650건을 처리합니다.
- 상담원 수는 상담원에게 넘어간 문의 수로 정합니다.
- 연결 비율은 넘어간 문의 수를 들어온 문의 수로 나눈 비율입니다.',
    '자료를 검토해 보고된 상담원 연결 비율이 집계와 맞는지 확인하고, 필요한 상담원 수를 다시 계산한 글을 작성하세요.',
    '- 보고된 비율이 집계로 계산한 비율보다 낮습니다. (자료: "- 상담원 연결 비율: 50%")
- 넘어간 문의 수로 계산하면 상담원이 5명 필요합니다. (자료: "상담원에게 넘어간 문의 수 | 3,250")',
    '3,250 / 5,000 = 65%
3,250 / 5,000 != 50%
3,250 / 650 = 5
1,750 + 3,250 = 5,000',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '자동 답변 도입 뒤 상담원 연결 비율 보고 확인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '처리 집계에서 상담원에게 넘어간 문의 수를 찾았는가', '3,250', NULL, 25),
    ('JUDGE', '연결 비율이 집계와 맞는지 확인했는가', NULL, '["넘어간 문의 수를 들어온 문의 수로 나눠 비율을 계산한다", "보고된 값과 다름을 짚는다"]', 30),
    ('JUDGE', '필요한 상담원 수를 다시 계산했는가', NULL, '["넘어간 문의 수를 한 명의 처리량으로 나눈다", "상담원을 줄일 수 있다는 보고의 결론을 다시 판단한다"]', 30),
    ('JUDGE', '보고를 어떻게 고칠지 적었는가', NULL, '["비율과 함께 건수를 싣게 한다", "인력 계획에 쓰기 전에 집계와 대조한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '음성 주문 인식률 보고의 범위 점검',
    '■ 상황
전국 가맹점 300곳의 전화 주문을 받는 직원 35명 규모의 치킨 프랜차이즈 본사입니다. 음성 인식으로 전화 주문을 받는 기능을 넣었는데, 지방 가맹점에서 주문이 잘못 들어온다는 불만이 이번 달에 22건 나왔습니다. 담당자가 인식률 보고를 다시 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 지역별 음성 인식 평가 결과
[음성 주문 인식 평가, 2026-05]

지역 | 평가한 주문 수 | 맞게 인식한 주문 수
수도권 | 500 | 470
영남권 | 300 | 231
호남권 | 200 | 150

■ 자료 2. 음성 주문 도입 결과 보고
[음성 주문 도입 결과 보고]

- 인식률: 94%
- 목표 인식률 90%를 넘었습니다.
- 다음 달부터 모든 가맹점에서 상담원 없이 음성 주문만 받습니다.

■ 자료 3. 음성 주문 운영 기준
[음성 주문 운영 기준]

- 인식률은 모든 지역의 평가 결과를 합쳐 계산합니다.
- 전체 인식률이 90% 이상일 때 상담원 없이 운영합니다.
- 인식률이 80%에 못 미치는 지역은 상담원 연결을 유지합니다.',
    '자료를 검토해 보고된 인식률이 기준대로 계산되었는지 확인하고, 상담원 없이 운영해도 되는지 판단한 보고서를 작성하세요.',
    '- 보고된 인식률은 수도권 평가 결과만으로 계산한 값입니다. (자료: "- 인식률: 94%")
- 호남권과 영남권은 인식률이 80%에 못 미쳐 상담원 연결을 유지해야 하는 지역입니다. (자료: "호남권 | 200 | 150")',
    '470 / 500 = 94%
470 + 231 + 150 = 851
500 + 300 + 200 = 1,000
851 / 1,000 < 90%
150 / 200 < 80%
231 / 300 < 80%',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '음성 주문 인식률 보고의 범위 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '도입 결과 보고에 적힌 인식률 값을 찾았는가', '94', NULL, 25),
    ('JUDGE', '인식률이 기준대로 계산되었는지 확인했는가', NULL, '["모든 지역의 결과를 합쳐 전체 인식률을 계산한다", "보고된 값이 한 지역만의 인식률임을 밝힌다"]', 30),
    ('JUDGE', '지역별 인식률을 기준에 견주었는가', NULL, '["영남권과 호남권의 인식률을 각각 계산한다", "두 지역이 상담원 연결을 유지해야 하는 기준에 든다는 점을 적는다"]', 25),
    ('JUDGE', '상담원 없이 운영해도 되는지 판단했는가', NULL, '["전체 인식률이 목표에 못 미치므로 미루자는 판단을 적는다", "지방 가맹점의 불만과 연결해 설명한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '자동 번역 품질 표본 검수 결과 확인',
    '■ 상황
직원 28명이 일하는 해외 직구 대행 회사입니다. 상품 설명을 자동 번역 모델로 한국어로 바꿔 올리고 있습니다. 번역이 어색해 상품을 잘못 샀다는 고객 문의가 이번 달에 16건 들어와, 담당자가 지난주 표본 검수 결과를 다시 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 번역 표본 검수 기록
[6월 2주 번역 표본 검수, 검수자 2명]

항목 | 값
검수한 문장 수 | 150
뜻이 틀린 문장 수 | 27
어색하지만 뜻은 맞는 문장 수 | 38

■ 자료 2. 번역 품질 주간 보고
[6월 2주 번역 품질 보고]

- 오류율: 8%
- 기준 이내로 자동 번역을 그대로 유지합니다.
- 검수 표본: 150문장

■ 자료 3. 번역 품질 기준
[번역 품질 기준]

- 오류율은 뜻이 틀린 문장 수를 검수한 문장 수로 나눈 비율입니다.
- 오류율이 10%를 넘으면 사람이 검수한 뒤에 올립니다.
- 어색하지만 뜻이 맞는 문장은 오류로 세지 않습니다.',
    '자료를 검토해 주간 보고의 오류율이 기준대로 계산되었는지 확인하고, 자동 번역을 그대로 유지해도 되는지 판단한 글을 작성하세요.',
    '- 보고된 오류율이 검수 기록의 뜻이 틀린 문장 수로 계산한 값보다 낮습니다. (자료: "- 오류율: 8%")',
    '27 / 150 = 18%
27 / 150 > 10%
27 / 150 != 8%',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '자동 번역 품질 표본 검수 결과 확인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '검수 기록에서 뜻이 틀린 문장 수를 찾았는가', '27', NULL, 25),
    ('JUDGE', '오류율이 기준대로 계산되었는지 확인했는가', NULL, '["뜻이 틀린 문장 수를 검수한 문장 수로 나눠 오류율을 구한다", "보고된 값과 다름을 짚는다"]', 30),
    ('JUDGE', '자동 번역을 유지해도 되는지 판단했는가', NULL, '["계산한 오류율이 기준을 넘는다는 점을 보인다", "사람이 검수한 뒤 올리는 방식으로 바꾸자고 제안한다"]', 25),
    ('JUDGE', '고객 문의와 연결해 조치를 적었는가', NULL, '["이미 올라간 상품 설명을 어떻게 점검할지 적는다", "보고 수치를 확인하는 절차를 제안한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '리뷰 감정 분류 학습 데이터 구성 점검',
    '■ 상황
직원 24명이 일하는 화장품 리뷰 분석 서비스 회사입니다. 고객 리뷰를 긍정, 부정, 중립으로 나누는 분류 모델을 새로 학습하려고 합니다. 학습을 맡은 담당자가 데이터 설명서와 실제 파일의 건수가 맞는지 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 학습 데이터 설명서
[리뷰 감정 데이터 설명서, 2026-05 작성]

- 전체 리뷰 수: 7,800건
- 분류: 긍정, 부정, 중립
- 수집 기간: 2025-10 ~ 2026-03
- 한 사람이 한 리뷰에 분류 하나를 붙였습니다.

■ 자료 2. 분류별 건수 집계
[train.csv 분류별 건수, 2026-06-02 집계]

분류 | 건수
긍정 | 3,200
부정 | 2,900
중립 | 1,400

■ 자료 3. 학습 데이터 준비 기준
[학습 데이터 준비 기준]

- 설명서의 전체 건수와 파일의 건수가 같아야 학습을 시작합니다.
- 가장 적은 분류가 전체의 20%에 못 미치면 그 분류의 리뷰를 더 모읍니다.
- 건수가 다르면 빠진 리뷰를 찾은 뒤 설명서를 고칩니다.',
    '자료를 검토해 학습을 바로 시작해도 되는지 판단하고, 시작 전에 해야 할 일을 순서대로 정리한 글을 작성하세요.',
    '- 설명서의 전체 건수가 파일의 분류별 건수를 더한 값보다 300건 많습니다. (자료: "- 전체 리뷰 수: 7,800건")
- 중립 분류가 전체의 20%에 못 미쳐 기준대로면 리뷰를 더 모아야 합니다. (자료: "중립 | 1,400")',
    '3,200 + 2,900 + 1,400 = 7,500
7,500 != 7,800
7,800 - 7,500 = 300
1,400 / 7,500 < 20%',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '리뷰 감정 분류 학습 데이터 구성 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '데이터 설명서에 적힌 전체 리뷰 수를 찾았는가', '7,800', NULL, 25),
    ('JUDGE', '학습을 바로 시작해도 되는지 판단했는가', NULL, '["분류별 건수를 더해 파일의 전체 건수를 구한다", "설명서의 건수와 다름을 짚고 기준에 따라 시작을 미룬다"]', 30),
    ('JUDGE', '분류 구성을 기준에 견주었는가', NULL, '["가장 적은 분류의 비율을 계산한다", "그 비율이 기준에 못 미친다는 점을 적는다"]', 25),
    ('JUDGE', '시작 전에 할 일을 순서대로 정리했는가', NULL, '["빠진 리뷰를 찾는 일을 먼저 둔다", "적은 분류의 리뷰를 더 모으는 일을 넣는다", "설명서를 고치는 일을 넣는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '상담 챗봇 답변 정확도 평가 결과 검증',
    '■ 상황
직원 31명이 일하는 안경 온라인 판매 회사입니다. 고객 문의에 먼저 답하는 상담 챗봇을 석 달째 쓰고 있습니다. 챗봇 답변이 틀렸다는 고객 항의가 지난주에 11건 들어와, 담당자가 이번 달 평가 결과를 다시 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 챗봇 답변 평가 표
[6월 챗봇 답변 평가, 상담팀 채점]

문의 종류 | 평가 문항 수 | 맞은 답변 수
배송 문의 | 80 | 68
환불 문의 | 70 | 49
계정 문의 | 50 | 41

■ 자료 2. 6월 챗봇 운영 보고
[6월 챗봇 운영 보고 요약]

- 평가 문항: 200개
- 전체 정확도: 85%
- 목표 정확도 80%를 넘어 상담원 연결 없이 챗봇이 먼저 답하는 범위를 넓힐 예정입니다.

■ 자료 3. 챗봇 운영 기준
[챗봇 운영 기준]

- 전체 정확도는 맞은 답변 수를 평가 문항 수로 나눈 비율입니다.
- 전체 정확도가 80%에 못 미치면 챗봇이 먼저 답하는 범위를 넓히지 않습니다.
- 문의 종류별 정확도가 75%에 못 미치는 종류는 상담원에게 바로 연결합니다.',
    '자료를 검토해 운영 보고의 정확도가 맞는지 확인하고, 챗봇이 먼저 답하는 범위를 넓혀도 되는지 판단한 보고서를 작성하세요.',
    '- 보고된 정확도가 평가 표의 맞은 답변 수로 계산한 값보다 높습니다. (자료: "- 전체 정확도: 85%")
- 환불 문의는 종류별 기준에도 못 미쳐 상담원에게 바로 연결해야 하는 대상입니다. (자료: "환불 문의 | 70 | 49")',
    '68 + 49 + 41 = 158
80 + 70 + 50 = 200
158 / 200 = 79%
158 / 200 != 85%
49 / 70 < 75%',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '상담 챗봇 답변 정확도 평가 결과 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '운영 보고에 적힌 전체 정확도 값을 찾았는가', '85', NULL, 25),
    ('JUDGE', '보고된 정확도가 맞는지 계산으로 확인했는가', NULL, '["평가 표의 맞은 답변 수를 더해 전체 정확도를 계산한다", "계산한 값이 보고된 값보다 낮고 목표에도 못 미침을 보인다"]', 30),
    ('JUDGE', '문의 종류별로 살펴봤는가', NULL, '["환불 문의의 정확도를 따로 계산한다", "종류별 기준에 못 미치는 종류를 짚는다"]', 25),
    ('JUDGE', '범위를 넓혀도 되는지 판단했는가', NULL, '["운영 기준을 근거로 넓히지 않는다는 판단을 적는다", "환불 문의를 상담원에게 바로 연결하자고 제안한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', 'AI 챗봇 답변 생성 토큰 사용량과 비용 증가 원인 조사',
    '■ 상황
직원 32명이 일하는 커머스 솔루션 회사로, 상품 설명 자동 생성과 고객 답변 추천 기능을 AI 모델 API로 제공합니다. 이번 달 첫 주까지 토큰 사용량이 지난주보다 늘었고, 과금 금액이 예상보다 높게 나왔습니다. 운영팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 모델 호출 로그
2026-04-06 09:12:33 INFO llm.call model=cs-reply-v2 promptTokens=1,840 completionTokens=310 cached=false
2026-04-06 09:12:33 INFO llm.call model=cs-reply-v2 promptTokens=1,840 completionTokens=310 cached=false
2026-04-06 09:15:02 INFO llm.call model=cs-reply-v2 promptTokens=760 completionTokens=145 cached=true
2026-04-06 09:21:47 INFO llm.call model=cs-reply-v3 promptTokens=2,905 completionTokens=480 cached=false
2026-04-06 09:30:18 WARN llm.call model=cs-reply-v2 promptTokens=4,120 completionTokens=95 cached=false reason=context_overflow

■ 자료 2. 모델 설정 파일
# ai-gateway/config.yml (4월 1일 배포본)
models:
  cs-reply-v2:
    max-input-tokens: 3,000
    temperature: 0.3
  cs-reply-v3:
    max-input-tokens: 8,000
    temperature: 0.1
cache:
  ttl-seconds: 3600
  hit-only: false

■ 자료 3. 운영팀 메일
보낸 사람: 운영팀 정현우
받는 사람: AI서비스팀
제목: 4월 1주 토큰 사용량 확인 요청

안녕하세요, 운영팀 정현우입니다.
4월 1주 토큰 사용량이 3월 4주보다 늘었습니다.
일평균 호출 수는 크게 바뀌지 않았는데 과금 금액만 올랐습니다.
모델 버전별 사용량을 분리해서 집계해 주시면 비용 절감안을 함께 만들어 보겠습니다.

■ 자료 4. 버전별 사용량 집계 표
[4월 1주 모델 버전별 토큰 사용량, 운영팀 집계]

버전 | 호출 수(건) | 입력 토큰 | 출력 토큰
v2 | 12,480 | 21,340,000 | 3,610,000
v3 | 5,210 | 14,970,000 | 2,505,000
합계 | 17,690 | 36,310,000 | 6,115,000',
    '자료를 검토해 토큰 사용량이 늘어난 원인을 정리하고, 오늘 적용할 조치와 버전을 정하는 기준을 우선순위로 제시해 A4 1쪽 보고서로 제출하세요.',
    '- v2의 입력 토큰 한도가 3,000이라 그보다 긴 요청은 컨텍스트가 잘리거나 실패합니다. (자료: "max-input-tokens: 3,000")
- 캐시 대상 설정이 hit-only: false로 되어 있어 캐시 저장이 안 되는 구조를 확인할 수 있습니다. (자료: "cache:
  ttl-seconds: 3600
  hit-only: false")',
    '12,480 + 5,210 = 17,690
21,340,000 + 14,970,000 = 36,310,000
3,610,000 + 2,505,000 = 6,115,000
4,120 > 3,000',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = 'AI 챗봇 답변 생성 토큰 사용량과 비용 증가 원인 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '설정 파일에서 입력 토큰 한도를 확인해 그 값을 찾았는가', '3,000', NULL, 25),
    ('JUDGE', '토큰 사용량이 늘어난 원인을 자료 근거로 설명했는가', NULL, '["버전별 호출 수와 토큰 사용량을 함께 인용한다", "캐시 설정과 로그의 cached 값을 대조해 캐시가 동작하지 않는다고 설명한다", "입력 토큰 한도를 넘는 요청이 로그에 있음을 근거로 든다"]', 30),
    ('JUDGE', '오늘 적용할 조치와 우선순위를 정했는가', NULL, '["캐시 저장 설정 수정을 먼저 할 일로 제시한다", "버전별 트래픽을 분산하는 방법을 적는다"]', 25),
    ('JUDGE', '이후 확인할 계획을 세웠는가', NULL, '["설정 수정 후 토큰 사용량을 다시 확인하는 시점을 적는다", "누가 어떤 값을 확인할지 역할이나 시점을 구체적으로 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', 'AI 수요 예측 서비스 오차율 증가 원인 조사',
    '■ 상황
직원 48명이 일하는 생활용품 온라인 쇼핑몰 회사입니다. 자사 브랜드 상품 3,200개 SKU를 대상으로 다음 달 발주량을 예측하는 수요 예측 모델을 운영합니다. 이번 달 초부터 카테고리별 오차율이 지난 분기보다 크게 올랐고, 재고가 남아 도는 상품과 품절이 동시에 생긴다는 구매팀 문의가 들어왔습니다. 데이터팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 카테고리별 예측 오차 집계표
[3월 카테고리별 예측 오차, 데이터팀 집계]

카테고리 | 학습 데이터 기간 | 평균 오차율(MAPE)
생활용품 | 2024-01 ~ 2025-12 | 18.4
주방용품 | 2024-01 ~ 2025-12 | 21.7
가전액세서리 | 2024-03 ~ 2025-12 | 26.9
합계(전체) | - | 22.3

■ 자료 2. 모델 설정 파일
# forecast-service/config/model.yaml (3월 2일 배포본)
model:
  name: demand-forecast-v2
  train-period-months: 18
  min-training-data-days: 365
  retrain-cycle-days: 30
  threshold:
    mape-warn: 20.0
    auto-rollback: true

■ 자료 3. 데이터 파이프라인 점검 메일
보낸 사람: 데이터팀 정훈
받는 사람: 구매팀, 데이터팀 구성원
제목: 3월 학습 데이터 수집 결과 공유

안녕하세요, 데이터팀입니다.
3월 1일 학습 데이터를 다시 수집해 모델 재학습을 진행했습니다.
수집 기간은 2024년 1월부터 2025년 12월까지 24개월치입니다.
카테고리별 상품 수는 생활용품 1,240개, 주방용품 1,180개, 가전액세서리 780개입니다.
재학습된 모델은 3월 2일에 배포했습니다.

■ 자료 4. 데이터팀 회의록
일시: 2026-03-05 14:00
참석: 데이터팀 3명, 구매팀 1명

- 3월 오차율이 20%를 넘는 카테고리가 있다고 공유되었습니다.
- 재학습 주기는 30일이라고 현재 운영 중입니다.
- 학습 데이터는 최소 1년(365일)이 필요 according? }]} — no, must be Korean only. Let me write:',
    '자료를 검토해 오차율이 올라간 원인을 정리하고, 오늘 할 조치와 재학습 주기를 보고서로 제출하세요.',
    '- 설정 파일의 경고 기준이 20.0이라, 회의록에서 말한 20% 기준과 같은 값입니다. (자료: "mape-warn: 20.0")
- 설정 파일의 학습 기간이 18개월인데 메일에는 24개월이라고 적혀 있어 서로 다릅니다. (자료: "train-period-months: 18")',
    '1,240 + 1,180 + 780 = 3,200
18 != 24
26.9 > 20.0',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = 'AI 수요 예측 서비스 오차율 증가 원인 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '설정 파일에서 오차율 경고 기준 값을 찾았는가', '20.0', NULL, 20),
    ('FIND', '가전액세서리의 평균 오차율을 표에서 찾았는가', '26.9', NULL, 20),
    ('JUDGE', '오차율 상승 원인을 자료 근거로 설명했는가', NULL, '["설정 파일의 학습 기간 값과 메일의 수집 기간이 다름을 지적한다", "카테고리별 오차율 표를 인용해 기준을 넘은 카테고리를 짚는다", "상품 수 합계가 전체와 맞는지 확인한다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["데이터 기간을 다시 맞출지 모델을 되돌릴지를 결정해 적는다", "구매팀과 확인할 사항을 함께 적는다"]', 20),
    ('JUDGE', '재발 막을 확인 방법을 제시했는가', NULL, '["재학습 주기와 데이터 기간을 다시 확인하는 시점을 적는다", "오차율 기준을 어떻게 관리할지 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', 'AI 문서 요약 API 응답 잘림과 실패율 급증 원인 분석',
    '■ 상황
직원 40명이 일하는 문서 요약 API 서비스 회사입니다. 지난주부터 요약 결과가 중간에 끊기는 사례가 늘고, 500 오류도 함께 증가했습니다. 개발팀이 원인을 파악하려고 아래 자료를 모았습니다.

■ 자료 1. API 게이트웨이 오류 로그
2026-03-09 14:02:11 WARN summary.api status=500 path=/v1/summarize latencyMs=30214
2026-03-09 14:05:47 WARN summary.api status=500 path=/v1/summarize latencyMs=30214
2026-03-09 14:07:03 ERROR summary.api status=502 path=/v1/summarize upstream=model-gw
2026-03-09 14:09:55 WARN summary.api status=200 path=/v1/summarize latencyMs=8450 truncated=true
2026-03-09 14:12:30 ERROR summary.api status=500 path=/v1/summarize latencyMs=30214

■ 자료 2. 요약 모델 설정 파일
# summary-service/config.yml (3월 배포본)
model:
  name: korean-summary-v2
  max-input-tokens: 4096
  max-output-tokens: 1024
  temperature: 0.3
service:
  timeout-seconds: 30
  retry-count: 2

■ 자료 3. 운영팀 메일
보낸 사람: 운영팀 정하늘
받는 사람: 개발팀
제목: 3월 1주 요약 API 오류 집계 결과 공유

안녕하세요, 운영팀입니다.
3월 1주(3월 2일~3월 8일) 요약 API 호출은 총 12,480건이었습니다.
이 중 500 오류는 312건, 502 오류는 47건 발생했습니다.
성공 응답 중 18.3%가 truncated=true로 기록되었고, 평균 응답 시간은 6.2초였습니다.
모델 입력 한도를 넘는 요청이 increasing 중이라고 합니다.

■ 자료 4. 고객 문의 요약
[3월 1주 고객사 문의, CS팀 수집]

- A사: "3페이지 보고서 요약이 절반만 나옵니다."
- B사: "어제 오후 2시 이후 요청이 대부분 실패합니다."
- C사: "응답이 30초 뒤에 오면 끊깁니다."
- D사: "한 번에 넣을 수 있는 글자 수를 알려달라."

CS팀 집계: 3월 1주 문의 63건, 이 중 요약 관련 41건',
    '자료를 검토해 요약 결과가 끊기고 실패하는 원인을 정리하고, 오늘 취할 조치와 재발 방지 계획을 우선순위를 붙여 보고서로 제출하세요.',
    '- 출력 토큰 한도가 정해져 있어 긴 문서를 넣으면 요약이 중간에 끊길 수 있습니다. (자료: "max-output-tokens: 1024")
- 서비스 제한시간이 30초로 설정되어 있어 호출자가 이 값을 확인할 수 있습니다. (자료: "timeout-seconds: 30")',
    '312 + 47 = 359
12,480 - 359 = 12,121
312 / 12,480 = 0.025',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = 'AI 문서 요약 API 응답 잘림과 실패율 급증 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '설정 파일에서 요약 길이와 관련된 값을 찾았는가', '1024', NULL, 20),
    ('FIND', '운영 메일의 실패 건수를 확인했는가', '312', NULL, 20),
    ('JUDGE', '원인을 자료 근거로 설명했는가', NULL, '["출력 토큰 한도와 입력 한도를 함께 언급한다", "평균 응답 시간과 제한시간을 비교해 실패 원인을 설명한다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["긴 문서를 나누어 요약하는 방법을 제시한다", "실패한 요청을 어떻게 다시 처리할지 적는다"]', 20),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["요약 길이를 정하는 기준을 바꿀지 판단한다", "변경 뒤 성공률을 다시 확인한다고 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', 'AI 코드 리뷰 서비스 오탐 급증 원인 조사',
    '■ 상황
직원 25명이 개발팀과 운영팀으로 나뉘어 일하는 스타트업입니다. 사내 개발자들이 쓰는 AI 코드 리뷰 서비스는 커밋을 올리면 변경된 코드를 읽고 문제 가능성을 알려주는 기능을 제공합니다. 지난주 화요일부터 서비스의 오탐률이 눈에 띄게 올라가면서 개발팀에서 불만이 커졌고, 운영팀이 원인을 찾기 위해 아래 자료를 모았습니다.

■ 자료 1. 서비스 이용 대시보드 캡처
[코드 리뷰 서비스 이용 대시보드]
기간: 3월 10일(화) ~ 3월 24일(화)

전체 리뷰 요청: 12,480건
전체 오탐 신고: 371건
오탐 신고율(전체): 2.97%

일별 오탐 신고 건수
3월 10일(화): 4건 / 리뷰 요청 690건
3월 11일(수): 5건 / 리뷰 요청 720건
3월 12일(목): 6건 / 리뷰 요청 745건
3월 13일(금): 9건 / 리뷰 요청 802건
3월 14일(토): 3건 / 리뷰 요청 260건
3월 15일(일): 4건 / 리뷰 요청 275건
3월 16일(월): 11건 / 리뷰 요청 845건
3월 17일(화): 26건 / 리뷰 요청 905건
3월 18일(수): 42건 / 리뷰 요청 960건
3월 19일(목): 58건 / 리뷰 요청 980건
3월 20일(금): 61건 / 리뷰 요청 945건
3월 21일(토): 22건 / 리뷰 요청 305건
3월 22일(일): 19건 / 리뷰 요청 320건
3월 23일(월): 63건 / 리뷰 요청 970건
3월 24일(화): 58건 / 리뷰 요청 910건

참고: 오탐 신고는 개발자가 결과 카드에서 ''부적절함'' 버튼을 눌러 접수됩니다.

■ 자료 2. 운영팀 메일
발신: 운영팀 김세훈
수신: 개발팀 전체
제목: 코드 리뷰 서비스 오탐 급증 관련 확인 요청 (3월 24일)

안녕하세요. 운영팀입니다.

지난주부터 오탐 신고가 늘고 있다는 문의가 여러 건 들어왔습니다. 서비스 자체의 변경 이력을 확인해 보니 3월 12일 목요일 오후에 리뷰 모델 버전을 v2.4에서 v2.5로 교체했습니다. 교체 시점에 모델 가중치 파일과 함께 프롬프트 템플릿도 새로 적용되었습니다.

다만 v2.5로 교체한 뒤에도 3월 16일 월요일까지는 신고 건수가 크게 늘지 않았습니다. 오히려 그 이후부터 증가 폭이 커졌습니다.

확인해 주실 사항 두 가지입니다.
첫째, 3월 12일 이후 리뷰 대상 저장소 구성에 변경이 있었는지.
둘째, 오탐 신고 건수가 늘어난 시점과 모델 교체 시점이 왜 다른지.

내일 오전 10시까지 회신 부탁드립니다.

■ 자료 3. 리뷰 대상 저장소 변경 로그
[저장소 변경 로그]

3월 12일 14:20 - 리뷰 모델 v2.5 적용 (운영팀 공지)
3월 13일 09:40 - 사내 모노레포 ''app-core'' 저장소에 모듈 3개 추가
3월 14일 20:15 - ''app-core'' 저장소 파일 1,240개 삭제 (리팩터링)
3월 16일 10:05 - ''app-core'' 저장소에 신규 서비스 모듈 ''pay-api'' 추가
3월 16일 10:20 - 리뷰 대상 저장소 목록에 ''pay-api'' 등록
3월 17일 09:00 - 외부 오픈소스 저장소 3개 리뷰 대상에 추가
3월 18일 15:30 - ''pay-api'' 저장소 파일 2,180개 커밋
3월 20일 11:00 - 리뷰 대상 저장소 수 47개에서 52개로 증가
3월 23일 09:15 - ''pay-api'' 저장소 파일 3,460개 커밋

참고: 리뷰 대상 저장소 수는 3월 16일 이전 47개, 이후 52개입니다.

■ 자료 4. 오탐 신고 유형 집계 표
[3월 10일 ~ 3월 24일 오탐 신고 유형 집계]

유형 / 신고 건수 / 비중
보안 취약점 오탐: 148건 / 39.9%
성능 저하 오탐: 62건 / 16.7%
스레드 안전성 오탐: 95건 / 25.6%
네이밍 규칙 오탐: 41건 / 11.1%
기타: 25건 / 6.7%
합계: 371건 / 100%

유형별 주요 대상 저장소
보안 취약점 오탐: pay-api, app-core
성능 저하 오탐: app-core, gateway
스레드 안전성 오탐: pay-api, worker-svc
네이밍 규칙 오탐: gateway, admin-ui
기타: 기타 저장소 12개',
    '자료를 검토해 오탐 신고가 늘어난 원인을 자료에 적힌 수치와 함께 정리하고, 오늘 당장 할 조치와 우선순위를 정해 보고서 형식으로 제출하세요. 보고서에는 원인 가설, 근거로 든 자료, 조치 순서와 예상 효과를 1,500자 이상 3,000자 이내로 작성해야 합니다.',
    '- 오탐 급증이 시작된 시점과 새 저장소 등록 시점이 일치한다는 사실은 모델 교체보다 리뷰 대상 확장과 관련이 있을 수 있음을 보여줍니다. (자료: "3월 16일 10:20 - 리뷰 대상 저장소 목록에 ''pay-api'' 등록")
- 저장소 수가 늘어난 시점을 알 수 있는 숫자로, 오탐 신고 증가와 함께 비교해야 합니다. (자료: "3월 20일 11:00 - 리뷰 대상 저장소 수 47개에서 52개로 증가")',
    '4 + 5 + 6 + 9 + 3 + 4 = 31
11 + 26 + 42 + 58 + 61 + 22 + 19 + 63 + 58 = 360
371 - 31 = 340
148 + 62 + 95 + 41 + 25 = 371
63 / 970 * 100 = 6.49',
    60, 65
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = 'AI 코드 리뷰 서비스 오탐 급증 원인 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '3월 16일 이전 리뷰 대상 저장소 수를 자료에서 찾았습니다.', '47', NULL, 15),
    ('FIND', '오탐 신고 유형 집계 표에서 가장 많은 신고가 접수된 유형을 찾았습니다.', '148', NULL, 15),
    ('JUDGE', '오탐 신고 증가 시점과 모델 교체 시점이 다른 사실을 자료에서 확인하고, 원인 가설을 수치와 함께 설명했는가', NULL, '["3월 12일 모델 교체 시점과 신고 급증 시점이 다르다는 점을 자료의 일별 수치로 지적한다", "3월 16일 이후 저장소 수 증가와 신고 건수 증가를 함께 언급한다", "자료에 적힌 일별 신고 건수와 유형별 집계를 하나 이상 인용한다"]', 20),
    ('JUDGE', '가설을 검증할 수 있는 확인 절차를 구체적으로 제시했는가', NULL, '["저장소별 오탐 신고 분포를 확인하는 방법을 제시한다", "신규 저장소 ''pay-api''의 커밋 규모를 근거로 삼는다", "모델 버전 교체와 저장소 확장 중 어느 쪽이 원인인지 구분할 수 있는 기준을 세운다"]', 20),
    ('JUDGE', '오늘 할 조치와 우선순위를 정하고 그 순서를 설명했는가', NULL, '["당장 취할 조치와 이후 점검할 조치를 구분해 적었다", "조치의 예상 효과를 수치 또는 근거와 함께 썼다", "재발 방지 절차를 포함했다"]', 20),
    ('JUDGE', '보고서가 요구 형식을 갖췄는가', NULL, '["원인, 조치, 우선순위 항목이 구분되어 있다", "1,500자 이상 3,000자 이내로 작성했다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== AI / 중급 (6개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '유해 게시물 자동 차단 기준 변경의 영향 분석',
    '■ 상황
하루 게시물 20만 건이 올라오는 직원 59명 규모의 지역 커뮤니티 앱 회사입니다. 지난주 자동 차단 기준을 바꾼 뒤 정상 게시물이 차단되었다는 이의 신청이 하루 수백 건으로 늘었습니다. 담당 팀이 차단 기준과 처리 결과를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 자동 차단 설정
# moderation/auto-block.yml (2026-06-03 수정)
model: toxicity-v4
block-threshold: 0.30
review-threshold: 0.20
appeal: enabled

■ 자료 2. 차단 기준 운영 문서
[자동 차단 운영 문서]

- 유해 점수가 0.80 이상이면 자동으로 차단합니다.
- 0.50 이상 0.80 미만이면 사람이 검토합니다.
- 기준을 바꿀 때는 표본으로 잘못 차단하는 비율을 먼저 잽니다.

■ 자료 3. 차단과 이의 신청 집계
[자동 차단 집계, 하루 평균]

기간 | 자동 차단 수 | 이의 신청 수 | 이의가 받아들여진 수
5월 4주 | 1,200 | 60 | 24
6월 1주 | 9,600 | 2,400 | 2,160

■ 자료 4. 6월 3일 변경 메모
[변경 메모]

- 유해 게시물 신고가 늘어 차단을 강화해 달라는 요청이 있었습니다.
- 차단 기준 점수를 낮췄습니다.
- 표본 점검은 생략했습니다.',
    '자료를 검토해 이의 신청이 늘어난 원인을 설정과 집계의 숫자로 설명하고, 차단 기준을 어떻게 조정할지와 잘못 차단된 게시물의 처리 방안을 보고서로 작성하세요.',
    '- 자동 차단 기준 점수가 운영 문서의 값보다 크게 낮아 사람이 검토하던 범위의 게시물까지 바로 차단됩니다. (자료: "block-threshold: 0.30")
- 차단 수가 여덟 배로 늘었고 이의 신청의 대부분이 받아들여졌습니다. (자료: "6월 1주 | 9,600 | 2,400 | 2,160")',
    '9,600 / 1,200 = 8
2,160 / 2,400 = 90%
24 / 60 = 40%
0.30 < 0.80',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '유해 게시물 자동 차단 기준 변경의 영향 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '집계에서 6월 1주의 하루 평균 자동 차단 수를 찾았는가', '9,600', NULL, 15),
    ('FIND', '집계에서 6월 1주에 이의가 받아들여진 수를 찾았는가', '2,160', NULL, 15),
    ('JUDGE', '이의 신청이 늘어난 원인을 숫자로 설명했는가', NULL, '["설정의 차단 기준 점수와 운영 문서의 값을 나란히 인용한다", "변경 전후의 자동 차단 수를 견준다", "이의가 받아들여진 비율을 변경 전후로 계산한다"]', 30),
    ('JUDGE', '차단 기준을 어떻게 조정할지 제안했는가', NULL, '["기준을 운영 문서의 값으로 되돌리거나 표본으로 잰 뒤 정한다", "신고가 늘어난 문제를 다룰 다른 방법을 적는다"]', 20),
    ('JUDGE', '잘못 차단된 게시물의 처리 방안을 냈는가', NULL, '["이의 신청을 하지 않은 게시물도 다시 검토한다", "차단된 이용자에게 알린다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '긴 계약서 요약의 조항 누락 원인 조사',
    '■ 상황
법무법인 80곳이 쓰는 직원 48명 규모의 계약서 검토 지원 서비스 회사입니다. 긴 계약서의 요약에 뒷부분 조항이 빠져 있다는 고객사 문의가 이번 달에 15건 들어왔습니다. 담당 팀이 요약 기능의 입력 처리를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 요약 기능 설정
# summarize/config.yml (2026-03-18 배포)
model: contract-sum-v2
max-input-tokens: 8,000
on-overflow: truncate-tail
notify-user: false

■ 자료 2. 계약서 길이 집계
[5월 요약 요청 계약서 길이]

항목 | 값
요약 요청 수 | 6,000
입력 길이가 8,000토큰을 넘은 요청 수 | 1,380
넘은 요청의 평균 길이(토큰) | 14,500

■ 자료 3. 요약 기능 품질 기준
[요약 기능 품질 기준]

- 계약서 전체를 읽고 요약합니다.
- 입력이 길어 한 번에 넣지 못하면 나눠서 요약한 뒤 합칩니다.
- 일부만 읽고 요약했을 때는 사용자에게 알립니다.

■ 자료 4. 고객사 문의 사례
[문의 사례]

- 42쪽 계약서의 요약에 손해배상 조항과 해지 조항이 없음
- 해당 계약서의 길이: 15,200토큰
- 두 조항은 계약서의 뒤쪽 3분의 1에 있음',
    '자료를 검토해 요약에 뒷부분 조항이 빠지는 원인을 설정과 집계로 설명하고, 영향을 받은 규모와 기능을 어떻게 고칠지 보고서로 작성하세요.',
    '- 입력이 한도를 넘으면 뒷부분을 잘라 내고 요약해 품질 기준과 다릅니다. (자료: "on-overflow: truncate-tail")
- 일부만 읽고 요약했다는 사실을 사용자에게 알리지 않습니다. (자료: "notify-user: false")
- 요약 요청의 5분의 1 넘게가 뒷부분이 잘린 채 요약되었습니다. (자료: "입력 길이가 8,000토큰을 넘은 요청 수 | 1,380")',
    '1,380 / 6,000 = 23%
14,500 - 8,000 = 6,500
15,200 > 8,000
15,200 - 8,000 = 7,200',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '긴 계약서 요약의 조항 누락 원인 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '길이 집계에서 입력 한도를 넘은 요청 수를 찾았는가', '1,380', NULL, 15),
    ('FIND', '길이 집계에서 한도를 넘은 요청의 평균 길이를 찾았는가', '14,500', NULL, 15),
    ('JUDGE', '조항이 빠지는 원인을 설정으로 설명했는가', NULL, '["한도를 넘으면 뒷부분을 잘라 내는 설정을 든다", "사례의 계약서 길이가 한도를 넘는다는 점을 계산으로 보인다", "품질 기준의 나눠서 요약하는 방식과 견준다"]', 30),
    ('JUDGE', '영향을 받은 규모를 계산했는가', NULL, '["한도를 넘은 요청이 전체에서 차지하는 비율을 계산한다", "넘은 요청에서 평균적으로 잘린 길이를 계산한다"]', 20),
    ('JUDGE', '기능을 어떻게 고칠지 제안했는가', NULL, '["긴 입력을 나눠 요약한 뒤 합치는 방식으로 바꾼다", "일부만 읽었을 때 사용자에게 알린다", "이미 요약된 긴 계약서를 다시 요약하는 방안을 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '학습용 분류 표시 작업의 품질 검수 결과 재확인',
    '■ 상황
병원 영상 판독을 돕는 모델을 만드는 직원 54명 규모의 의료 인공지능 회사입니다. 외부 업체에 맡긴 분류 표시 작업이 검수를 통과했다는 보고가 올라왔습니다. 모델 학습 담당자가 전체 일치 기록을 보고 이상하게 여겨 아래 자료를 모았습니다.

■ 자료 1. 작업자 간 일치 기록
[분류 표시 일치 기록, 두 작업자가 같은 영상에 표시]

항목 | 값
두 작업자가 모두 표시한 영상 수 | 1,000
두 작업자의 표시가 같은 영상 수 | 720

■ 자료 2. 외부 업체 검수 보고
[분류 표시 작업 검수 보고]

- 검수 방법: 영상 50건을 뽑아 확인
- 뽑은 영상 가운데 표시가 같은 영상: 47건
- 일치율 94%로 검수를 통과했습니다.
- 뽑은 영상은 업체가 골랐습니다.

■ 자료 3. 분류 표시 품질 기준
[분류 표시 품질 기준]

- 일치율은 두 작업자가 모두 표시한 영상 전체로 계산합니다.
- 일치율이 85% 이상이어야 학습에 씁니다.
- 기준에 못 미치면 표시가 갈린 영상을 전문의가 다시 봅니다.

■ 자료 4. 표시가 갈린 영상 내역 요약
[표시가 갈린 영상 요약]

- 표시가 갈린 영상: 280건
- 이 가운데 초기 병변 영상: 196건
- 작업 지침에 초기 병변의 판단 예시가 없습니다.',
    '자료를 검토해 검수 보고의 일치율이 품질 기준에 맞게 계산되었는지 확인하고, 이 자료를 학습에 써도 되는지와 다음 조치를 보고서로 작성하세요.',
    '- 전체로 계산한 일치율은 품질 기준에 못 미칩니다. (자료: "두 작업자의 표시가 같은 영상 수 | 720")
- 업체가 고른 영상만으로 계산해 일치율이 높게 나왔습니다. (자료: "- 뽑은 영상은 업체가 골랐습니다.")
- 표시가 갈린 영상의 대부분이 초기 병변이라 지침의 빈틈이 원인으로 보입니다. (자료: "- 이 가운데 초기 병변 영상: 196건")',
    '720 / 1,000 = 72%
720 / 1,000 < 85%
47 / 50 = 94%
1,000 - 720 = 280
196 / 280 = 70%',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '학습용 분류 표시 작업의 품질 검수 결과 재확인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '일치 기록에서 두 작업자의 표시가 같은 영상 수를 찾았는가', '720', NULL, 15),
    ('FIND', '요약에서 표시가 갈린 영상 가운데 초기 병변 영상 수를 찾았는가', '196', NULL, 15),
    ('JUDGE', '일치율이 기준에 맞게 계산되었는지 확인했는가', NULL, '["전체 영상으로 일치율을 다시 계산한다", "보고의 일치율이 뽑은 영상만으로 계산한 값임을 밝힌다", "업체가 영상을 골랐다는 점을 문제로 든다"]', 30),
    ('JUDGE', '학습에 써도 되는지 판단했는가', NULL, '["다시 계산한 일치율이 기준에 못 미친다는 점을 보인다", "지금 상태로는 쓰지 않는다는 판단을 적는다"]', 20),
    ('JUDGE', '다음 조치를 정했는가', NULL, '["표시가 갈린 영상을 전문의가 다시 보게 한다", "초기 병변의 판단 예시를 지침에 넣는다", "검수할 영상을 누가 뽑을지 정한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '새 답변 모델 교체 뒤 응답 지연 원인 분석',
    '■ 상황
기업 고객 90곳에 고객 상담 자동 답변을 제공하는 직원 46명 규모의 상담 솔루션 회사입니다. 지난주 답변 모델을 새 버전으로 바꾼 뒤 답변이 늦게 나온다는 고객사 문의가 13건 들어왔습니다. 담당 팀이 교체 전후 수치를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 모델별 생성 속도 측정
[답변 모델 생성 속도 측정, 같은 서버]

모델 | 초당 생성 토큰 수
answer-v2(이전) | 80
answer-v3(현재) | 40

■ 자료 2. 답변 길이 집계
[6월 2주 답변 길이 집계]

항목 | 값
답변 한 건의 평균 토큰 수 | 120
가장 긴 답변의 토큰 수 | 400

■ 자료 3. 서비스 수준 약정 발췌
[고객사 서비스 수준 약정]

- 답변은 평균 2초 안에 완성되어야 합니다.
- 약정을 지키지 못한 달은 이용 요금의 일부를 돌려줍니다.

■ 자료 4. 모델 교체 검토 메모
[answer-v3 교체 검토 메모]

- 답변 정확도 평가는 이전 모델보다 높았습니다.
- 생성 속도는 측정했지만 약정과 견주지 않았습니다.
- 교체 승인: 제품 책임자 곽민서',
    '자료를 검토해 답변이 늦어진 원인을 계산으로 설명하고, 약정을 지키기 위한 방안과 교체 검토 절차의 보완점을 보고서로 작성하세요.',
    '- 새 모델의 생성 속도가 이전의 절반이라 같은 길이의 답변에 두 배의 시간이 걸립니다. (자료: "answer-v3(현재) | 40")
- 교체 전에 약정의 답변 시간을 지킬 수 있는지 계산하지 않았습니다. (자료: "- 생성 속도는 측정했지만 약정과 견주지 않았습니다.")',
    '120 / 40 = 3
3 > 2
120 / 80 = 1.5
1.5 < 2
400 / 40 = 10',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '새 답변 모델 교체 뒤 응답 지연 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '속도 측정에서 현재 모델의 초당 생성 토큰 수를 찾았는가', '40', NULL, 15),
    ('FIND', '답변 길이 집계에서 답변 한 건의 평균 토큰 수를 찾았는가', '120', NULL, 15),
    ('JUDGE', '답변이 늦어진 원인을 계산으로 설명했는가', NULL, '["평균 토큰 수를 현재 모델의 생성 속도로 나눠 평균 답변 시간을 구한다", "그 시간이 약정의 시간을 넘는다는 점을 보인다", "이전 모델로 같은 계산을 해 견준다"]', 35),
    ('JUDGE', '약정을 지키기 위한 방안을 제안했는가', NULL, '["이전 모델로 되돌리거나 서버를 늘리는 등 방안을 든다", "방안마다 정확도와 속도 가운데 무엇을 잃는지 적는다"]', 20),
    ('JUDGE', '교체 검토 절차의 보완점을 짚었는가', NULL, '["속도를 약정과 견주지 않았다는 메모를 든다", "교체 전에 약정 기준으로 계산하는 항목을 넣자고 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '상품 추천 모델의 평가 점수와 실제 성과 차이 조사',
    '■ 상황
회원 60만 명인 직원 66명 규모의 패션 쇼핑 앱 회사입니다. 새 추천 모델이 사내 평가에서는 높은 점수를 받았는데 실제 서비스에 넣자 추천 상품 클릭률이 오히려 떨어졌습니다. 담당 팀이 평가 과정을 다시 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 사내 평가 결과
[추천 모델 v5 사내 평가, 2026-05-20]

항목 | 값
평가 데이터 건수 | 10,000
맞힌 건수 | 9,100

■ 자료 2. 평가 데이터 점검 기록
[평가 데이터 점검, 2026-06-05]

- 평가 데이터 중 학습 데이터에도 들어 있는 건수: 2,300
- 겹친 건을 뺀 평가 데이터에서 맞힌 건수: 5,621
- 학습 데이터 기간: 2026-01-01 ~ 2026-04-30
- 평가 데이터 기간: 2026-04-10 ~ 2026-05-10

■ 자료 3. 모델 평가 기준
[추천 모델 평가 기준]

- 평가 데이터는 학습 데이터의 마지막 날짜 다음 날부터 모읍니다.
- 학습 데이터와 겹치는 건이 있으면 빼고 다시 평가합니다.
- 다시 평가한 정확도가 80% 이상일 때만 서비스에 넣습니다.

■ 자료 4. 서비스 적용 결과
[추천 모델 v5 적용 1주 결과]

- 추천 상품 클릭률: 적용 전 6.1%, 적용 뒤 5.4%
- 적용 범위: 전체 회원
- 적용 결정 근거: 사내 평가 정확도 91%',
    '자료를 검토해 평가 점수와 실제 성과가 달랐던 원인을 정리하고, 지금 모델을 계속 쓸지와 평가 과정에서 고칠 점을 보고서로 작성하세요.',
    '- 모델이 이미 본 데이터로 평가해 정확도가 실제보다 높게 나왔습니다. (자료: "- 평가 데이터 중 학습 데이터에도 들어 있는 건수: 2,300")
- 평가 데이터의 시작 날짜가 학습 데이터의 마지막 날짜보다 앞서 기간이 겹칩니다. (자료: "- 평가 데이터 기간: 2026-04-10 ~ 2026-05-10")',
    '9,100 / 10,000 = 91%
10,000 - 2,300 = 7,700
5,621 / 7,700 = 73%
5,621 / 7,700 < 80%',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '상품 추천 모델의 평가 점수와 실제 성과 차이 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '점검 기록에서 학습 데이터와 겹친 평가 데이터 건수를 찾았는가', '2,300', NULL, 15),
    ('FIND', '점검 기록에서 겹친 건을 뺀 뒤 맞힌 건수를 찾았는가', '5,621', NULL, 15),
    ('JUDGE', '평가 점수가 높게 나온 원인을 자료 근거로 설명했는가', NULL, '["학습 데이터와 평가 데이터의 기간이 겹친다는 점을 날짜로 보인다", "겹친 건수를 근거로 든다", "평가 기준의 어느 항목을 어겼는지 적는다"]', 20),
    ('JUDGE', '겹친 건을 빼고 정확도를 다시 계산했는가', NULL, '["겹친 건을 뺀 평가 데이터 건수를 구한다", "다시 계산한 정확도가 기준에 못 미침을 보인다"]', 20),
    ('JUDGE', '지금 모델을 계속 쓸지 판단했는가', NULL, '["클릭률이 떨어진 적용 결과를 근거로 든다", "이전 모델로 되돌리거나 적용 범위를 줄이는 안을 낸다"]', 15),
    ('JUDGE', '평가 과정에서 고칠 점을 적었는가', NULL, '["평가 데이터 기간을 자동으로 검사하는 방법을 제안한다", "적용 전에 일부 회원에게만 먼저 넣는 절차를 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '문서 요약 기능의 월 사용 비용 초과 원인 분석',
    '■ 상황
기업 고객 140곳에 회의록 요약 기능을 제공하는 직원 52명 규모의 업무 도구 회사입니다. 요약에 쓰는 외부 언어 모델의 6월 청구 금액이 예산을 넘었다는 재무팀 연락을 받았습니다. 담당 팀이 원인을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 6월 모델 사용량 집계
[summary-service 6월 사용량]

항목 | 값
요약 요청 수 | 120,000
요청 한 건의 평균 출력 토큰 | 1,500
출력 토큰 1,000,000개당 요금(원) | 4,000

■ 자료 2. 요약 기능 배포 설정
# summary-service/model.yml (2026-05-27 배포)
model: external-large
max-output-tokens: 2000
temperature: 0.2
prompt-version: v7

■ 자료 3. 요약 기능 설계 문서
[회의록 요약 기능 설계]

- 요약은 500자 안팎으로 만들고 출력 토큰은 800개로 제한합니다.
- 월 요청 120,000건을 기준으로 예산을 잡습니다.
- 월 예산은 500,000원입니다.

■ 자료 4. 5월 27일 변경 기록
[변경 기록]

- 긴 회의록의 요약이 중간에 끊긴다는 문의 2건이 있어 출력 제한을 올렸습니다.
- 비용 영향은 검토하지 않았습니다.
- 승인: 제품 담당 유하람',
    '자료를 검토해 청구 금액이 예산을 넘은 원인을 계산으로 설명하고, 비용을 예산 안으로 되돌릴 방법과 문의 2건에 대한 대안을 보고서로 작성하세요.',
    '- 출력 제한이 설계 문서의 값보다 크게 배포되어 요청 한 건의 평균 출력이 늘었습니다. (자료: "max-output-tokens: 2000")
- 평균 출력이 설계 제한의 두 배에 가까워 요금도 그만큼 늘었습니다. (자료: "요청 한 건의 평균 출력 토큰 | 1,500")',
    '120,000 * 1,500 = 180,000,000
180,000,000 / 1,000,000 * 4,000 = 720,000
720,000 > 500,000
120,000 * 800 / 1,000,000 * 4,000 = 384,000
2000 != 800',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '문서 요약 기능의 월 사용 비용 초과 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배포 설정에서 출력 토큰 제한 값을 찾았는가', '2000', NULL, 15),
    ('FIND', '사용량 집계에서 요청 한 건의 평균 출력 토큰을 찾았는가', '1,500', NULL, 15),
    ('JUDGE', '예산을 넘은 원인을 계산으로 설명했는가', NULL, '["요청 수와 평균 출력 토큰으로 6월 요금을 계산한다", "계산한 요금이 월 예산을 넘는다는 점을 보인다", "출력 제한 설정과 설계 문서의 값을 나란히 인용한다"]', 25),
    ('JUDGE', '비용을 예산 안으로 되돌릴 방법을 제안했는가', NULL, '["출력 제한을 설계 값으로 되돌렸을 때의 요금을 계산한다", "되돌린 요금이 예산 안인지 확인한다"]', 15),
    ('JUDGE', '끊긴 요약 문의에 대한 대안을 냈는가', NULL, '["긴 회의록만 따로 처리하는 방법을 제안한다", "모든 요청의 제한을 올리지 않아도 되는 이유를 적는다"]', 15),
    ('JUDGE', '변경 절차의 빈틈을 짚었는가', NULL, '["비용 영향을 검토하지 않았다는 변경 기록을 든다", "설정 변경 때 비용을 계산하는 절차를 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== AI / 고급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '사내 문서 질의응답 기능의 임원 문서 노출 사고 분석',
    '■ 상황
직원 900명이 쓰는 사내 문서 질의응답 기능을 운영하는 직원 130명 규모의 그룹웨어 개발 회사입니다. 일반 직원이 질문하자 임원 전용 인사 문서의 내용이 답변에 섞여 나왔다는 신고가 접수되었습니다. 담당 팀이 문서 검색 단계의 권한 처리를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 문서 색인 구성 집계
[질의응답용 문서 색인, 2026-06-08 기준]

접근 등급 | 문서 수
전 직원 공개 | 41,000
부서 한정 | 12,500
임원 전용 | 1,900
합계 | 55,400

■ 자료 2. 검색 단계 코드
# qa/retriever.py (2026-05-26 배포)
def retrieve(question, user):
    hits = index.search(embed(question), top_k=8)
    # 권한 확인은 색인 단계에서 처리된다고 가정
    return hits

■ 자료 3. 색인 작업 설정
# qa/indexer.yml (2026-05-26 수정)
sources: [wiki, drive, hr-archive]
access-filter: none
include-metadata: [title, updated_at]

■ 자료 4. 질의응답 기능 보안 설계
[질의응답 기능 보안 설계]

- 답변에는 질문한 사람이 볼 수 있는 문서만 씁니다.
- 색인에는 문서의 접근 등급을 함께 저장합니다.
- 검색 단계에서 질문한 사람의 등급으로 걸러 냅니다.

■ 자료 5. 답변 기록 점검
[답변 기록 점검, 2026-05-26 ~ 2026-06-08]

항목 | 값
전체 답변 수 | 64,000
임원 전용 문서가 근거로 쓰인 답변 수 | 2,240
이 중 임원이 아닌 직원에게 나간 답변 수 | 2,180',
    '자료를 검토해 권한 없는 문서가 답변에 쓰인 원인을 설계와 견주어 설명하고, 노출 규모와 지금 할 조치, 재발 방지 방안을 기술 보고서로 작성하세요.',
    '- 색인 작업이 접근 등급을 거르지도 저장하지도 않아 모든 문서가 구분 없이 들어갔습니다. (자료: "access-filter: none")
- 검색 단계는 색인 단계가 걸러 준다고 보고 권한을 확인하지 않아 어느 단계에서도 걸러지지 않았습니다. (자료: "# 권한 확인은 색인 단계에서 처리된다고 가정")
- 임원 전용 문서가 쓰인 답변의 거의 전부가 권한 없는 직원에게 나갔습니다. (자료: "이 중 임원이 아닌 직원에게 나간 답변 수 | 2,180")',
    '41,000 + 12,500 + 1,900 = 55,400
2,240 - 2,180 = 60
2,240 / 64,000 = 3.5%
2,180 > 60',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '사내 문서 질의응답 기능의 임원 문서 노출 사고 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '답변 기록 점검에서 임원이 아닌 직원에게 나간 답변 수를 찾았는가', '2,180', NULL, 10),
    ('FIND', '색인 구성에서 임원 전용 문서 수를 찾았는가', '1,900', NULL, 10),
    ('JUDGE', '원인을 설계와 견주어 설명했는가', NULL, '["색인 작업 설정에 접근 등급 처리가 없다는 점을 든다", "검색 단계 코드가 권한을 확인하지 않는다는 점을 든다", "설계의 두 단계 요구와 견줘 두 단계 모두 빠졌다는 점을 짚는다"]', 25),
    ('JUDGE', '노출 규모를 숫자로 밝혔는가', NULL, '["임원 전용 문서가 쓰인 답변 수와 권한 없는 직원에게 나간 수를 든다", "전체 답변에서 차지하는 비율을 계산한다", "부서 한정 문서도 같은 문제가 있을 수 있다는 점을 짚는다"]', 20),
    ('JUDGE', '지금 할 조치를 정했는가', NULL, '["기능을 멈추거나 임원 전용과 부서 한정 문서를 색인에서 뺀다", "노출된 문서와 받은 사람을 확인해 관련 부서에 알린다"]', 20),
    ('JUDGE', '재발 방지 방안을 냈는가', NULL, '["색인에 접근 등급을 저장하고 검색 단계에서 거른다", "등급이 다른 계정으로 질문해 보는 시험을 배포 전에 한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '검색 결과 순위 모델 교체 실험의 지표 해석 검토',
    '■ 상황
월 검색 900만 회 규모의 직원 105명 규모의 구인 구직 플랫폼 회사입니다. 새 순위 모델이 공고 누름 비율을 크게 높였다는 실험 결과가 나와 전면 교체를 앞두고 있습니다. 그런데 같은 기간 지원 완료 수는 오히려 줄어 담당 팀이 실험 지표를 다시 살펴보려고 아래 자료를 모았습니다.

■ 자료 1. 순위 모델 실험 결과
[순위 모델 실험, 2026-05-18 ~ 2026-05-31]

집단 | 검색 수 | 공고를 누른 수 | 지원 완료 수
기존 모델 | 500,000 | 150,000 | 30,000
새 모델 | 500,000 | 210,000 | 25,200

■ 자료 2. 실험 결과 보고
[순위 모델 실험 결과 보고]

- 공고 누름 비율이 30%에서 42%로 올랐습니다.
- 새 모델로 전면 교체를 제안합니다.
- 지원 완료 수는 집계 중이라 넣지 않았습니다.

■ 자료 3. 새 모델의 학습 목표
[새 순위 모델 학습 설정]

- 학습 목표: 공고 누름 여부
- 학습 자료: 최근 3개월 검색과 누름 기록
- 지원 완료 여부는 학습에 쓰지 않았습니다.

■ 자료 4. 서비스 핵심 지표 정의
[서비스 핵심 지표]

- 핵심 지표는 검색 한 번당 지원 완료 수입니다.
- 공고 누름 비율은 보조 지표입니다.
- 핵심 지표가 나빠지는 변경은 적용하지 않습니다.

■ 자료 5. 누른 공고의 특성 비교
[누른 공고의 특성]

항목 | 기존 모델 | 새 모델
제목에 높은 연봉을 내세운 공고 비율 | 12% | 41%
누른 뒤 10초 안에 돌아온 비율 | 18% | 47%',
    '자료를 검토해 실험 결과 보고의 결론이 핵심 지표에 비추어 타당한지 확인하고, 누름은 늘었는데 지원이 줄어든 이유와 모델 교체에 대한 판단을 기술 보고서로 작성하세요.',
    '- 새 모델은 공고를 누른 수는 늘었지만 지원 완료 수는 줄었습니다. (자료: "새 모델 | 500,000 | 210,000 | 25,200")
- 보고가 핵심 지표를 빼고 보조 지표만으로 결론을 냈습니다. (자료: "- 지원 완료 수는 집계 중이라 넣지 않았습니다.")
- 눌러 본 뒤 바로 돌아오는 비율이 높아져 누름이 지원으로 이어지지 않습니다. (자료: "누른 뒤 10초 안에 돌아온 비율 | 18% | 47%")',
    '150,000 / 500,000 = 30%
210,000 / 500,000 = 42%
30,000 - 25,200 = 4,800
4,800 / 30,000 = 16%
25,200 / 210,000 = 12%
30,000 / 150,000 = 20%',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '검색 결과 순위 모델 교체 실험의 지표 해석 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '실험 결과에서 새 모델의 지원 완료 수를 찾았는가', '25,200', NULL, 20),
    ('JUDGE', '보고의 결론이 핵심 지표에 비추어 타당한지 확인했는가', NULL, '["두 모델의 검색 한 번당 지원 완료 수 또는 지원 완료 수를 견준다", "새 모델에서 지원 완료가 얼마나 줄었는지 계산한다", "보고가 핵심 지표를 뺐다는 점을 짚는다"]', 30),
    ('JUDGE', '누름은 늘었는데 지원이 줄어든 이유를 설명했는가', NULL, '["학습 목표가 누름 여부뿐이라는 점을 든다", "누른 뒤 바로 돌아온 비율이 높아졌다는 점을 든다", "누른 공고 가운데 지원으로 이어진 비율을 두 모델로 계산한다"]', 30),
    ('JUDGE', '모델 교체에 대한 판단을 냈는가', NULL, '["핵심 지표가 나빠지므로 교체하지 않는다는 판단을 적는다", "지원 완료를 학습 목표에 넣는 등 개선 방향을 제안한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '추론 서버 운영 비용과 실제 사용량 대조 분석',
    '■ 상황
하루 12만 건의 상품 사진 분류 요청을 처리하는 직원 87명 규모의 중고 거래 앱 회사입니다. 사진 분류 모델을 돌리는 그래픽 처리 장치 서버 비용이 예산의 세 배 가까이 나왔다는 재무팀 연락을 받았습니다. 담당 팀이 서버 대수와 사용량을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 5월 추론 서버 청구 내역
[5월 추론 서버 청구 내역]

항목 | 값
서버 대수 | 4
서버 한 대 월 요금(원) | 2,160,000
청구 금액(원) | 8,640,000

■ 자료 2. 추론 서버 사용량 집계
[5월 추론 서버 사용량]

항목 | 값
하루 평균 분류 요청 수 | 120,000
서버 한 대가 하루에 처리할 수 있는 요청 수 | 400,000
서버 평균 사용률 | 15%

■ 자료 3. 추론 서버 예산 문서
[2026년 추론 서버 예산]

- 월 예산: 3,000,000원
- 서버 대수는 하루 요청 수를 감당하는 최소 대수에 예비 한 대를 더합니다.
- 대수를 늘릴 때는 사용량 근거를 붙입니다.

■ 자료 4. 서버 증설 기록
[추론 서버 증설 기록]

2026-02-10 2대로 운영 시작
2026-03-28 봄 행사 대비 4대로 증설
2026-04-15 봄 행사 종료
비고: 행사 뒤 대수 조정 기록 없음

■ 자료 5. 5월 운영 보고
[5월 추론 서버 운영 보고]

- 요청 실패 없이 안정적으로 운영했습니다.
- 서버 비용은 행사 대비 증설분이 반영된 금액입니다.
- 대수는 현재 수준 유지를 건의합니다.',
    '자료를 검토해 서버 비용이 예산을 넘은 원인을 계산으로 설명하고, 적정 서버 대수와 그때의 비용, 운영 보고의 건의에 대한 의견을 기술 보고서로 작성하세요.',
    '- 하루 요청 수는 서버 한 대로도 감당할 수 있는데 네 대를 쓰고 있습니다. (자료: "서버 대수 | 4")
- 행사 대비로 늘린 서버를 행사가 끝난 뒤에도 줄이지 않았습니다. (자료: "비고: 행사 뒤 대수 조정 기록 없음")
- 사용률이 낮아 서버 대부분이 놀고 있습니다. (자료: "서버 평균 사용률 | 15%")',
    '4 * 2,160,000 = 8,640,000
8,640,000 > 3,000,000
120,000 < 400,000
2 * 2,160,000 = 4,320,000
2,160,000 < 3,000,000',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '추론 서버 운영 비용과 실제 사용량 대조 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '청구 내역에서 5월 청구 금액을 찾았는가', '8,640,000', NULL, 15),
    ('FIND', '사용량 집계에서 서버 한 대가 하루에 처리할 수 있는 요청 수를 찾았는가', '400,000', NULL, 10),
    ('JUDGE', '비용이 예산을 넘은 원인을 계산으로 설명했는가', NULL, '["서버 대수와 한 대 요금을 곱해 청구 금액을 확인한다", "청구 금액이 월 예산을 넘는다는 점을 보인다", "행사 뒤에도 대수를 줄이지 않은 증설 기록을 든다"]', 25),
    ('JUDGE', '적정 서버 대수를 근거와 함께 제시했는가', NULL, '["하루 요청 수와 한 대의 처리 능력을 견준다", "예산 문서의 규칙대로 최소 대수에 예비 한 대를 더한다", "그때의 월 비용을 계산한다"]', 25),
    ('JUDGE', '운영 보고의 건의에 대한 의견을 냈는가', NULL, '["현재 수준 유지 건의에 반대하는 근거를 사용률로 든다", "계산한 비용이 예산과 견줘 어떤지 적고 추가로 줄일 방법을 덧붙인다"]', 15),
    ('JUDGE', '재발 방지 방법을 제안했는가', NULL, '["행사 대비 증설에 끝나는 날짜를 함께 정하게 한다", "사용률이 낮으면 알리는 장치를 둔다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '상담 요약 모델 학습 자료의 개인정보 처리 점검',
    '■ 상황
통신사 상담 기록으로 상담 요약 모델을 학습하는 직원 125명 규모의 인공지능 개발 회사입니다. 학습 자료에는 개인정보가 없다고 보고되어 있었는데, 모델이 요약에 실제 전화번호처럼 보이는 숫자를 적어 냈다는 시험 결과가 나왔습니다. 담당 팀이 학습 자료를 점검하려고 아래 자료를 모았습니다.

■ 자료 1. 학습 자료 개인정보 검출 결과
[train-2026-05 개인정보 검출, 2026-06-08 실행]

항목 | 검출된 행 수
전체 행 수 | 380,000
주민등록번호 모양 | 0
전자우편 주소 모양 | 0
전화번호 모양 | 4,560

■ 자료 2. 가리기 처리 설정
# preprocess/masking.yml (2026-04-15 수정)
rules:
  - type: resident-number
    replace: "[주민번호]"
  - type: email
    replace: "[전자우편]"
on-error: continue

■ 자료 3. 학습 자료 준비 완료 보고
[train-2026-05 준비 완료 보고, 2026-05-02]

- 개인정보 가리기 처리 완료
- 검출 결과: 0건
- 검출 범위: 주민등록번호, 전자우편 주소
- 승인: 자료 책임자 변지호

■ 자료 4. 개인정보 처리 기준
[학습 자료 개인정보 처리 기준]

- 주민등록번호, 전자우편 주소, 전화번호, 주소를 모두 가립니다.
- 검출은 기준의 모든 항목에 대해 합니다.
- 한 건이라도 남으면 그 자료로 학습하지 않습니다.

■ 자료 5. 4월 15일 변경 메모
[변경 메모]

- 전화번호 규칙이 상담 접수 번호까지 가려 요약 품질이 떨어진다는 의견이 있었습니다.
- 규칙을 고치는 대신 전화번호 규칙을 잠시 뺐습니다.
- 다시 넣는 일정은 정하지 않았습니다.',
    '자료를 검토해 학습 자료에 전화번호가 남은 원인과 규모를 정리하고, 이미 학습한 모델과 자료를 어떻게 처리할지와 절차의 개선안을 기술 보고서로 작성하세요.',
    '- 개인정보가 없다고 보고된 자료에 전화번호 모양이 수천 행 남아 있습니다. (자료: "전화번호 모양 | 4,560")
- 준비 완료 보고의 검출은 기준의 일부 항목만 대상으로 해 전화번호가 빠졌습니다. (자료: "- 검출 범위: 주민등록번호, 전자우편 주소")
- 가리기 설정에서 전화번호 규칙을 뺀 뒤 다시 넣지 않았습니다. (자료: "- 규칙을 고치는 대신 전화번호 규칙을 잠시 뺐습니다.")',
    '4,560 / 380,000 = 1.2%
4,560 > 0
380,000 - 4,560 = 375,440',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '상담 요약 모델 학습 자료의 개인정보 처리 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '검출 결과에서 검출된 행 수가 0이 아닌 항목의 행 수를 찾았는가', '4,560', NULL, 15),
    ('FIND', '검출 결과에서 학습 자료의 전체 행 수를 찾았는가', '380,000', NULL, 15),
    ('JUDGE', '전화번호가 남은 원인을 자료 근거로 설명했는가', NULL, '["가리기 설정에 전화번호 규칙이 없다는 점을 든다", "규칙을 뺀 경위를 변경 메모로 설명한다", "준비 완료 보고의 검출 범위가 기준보다 좁았다는 점을 짚는다"]', 25),
    ('JUDGE', '남은 규모를 숫자로 밝혔는가', NULL, '["전화번호 모양이 검출된 행 수를 든다", "전체 행 수에서 차지하는 비율을 계산한다"]', 15),
    ('JUDGE', '이미 학습한 모델과 자료의 처리 방안을 정했는가', NULL, '["기준에 따라 이 자료로 학습한 모델을 쓰지 않는다고 판단한다", "자료를 다시 가린 뒤 검출을 다시 한다", "모델을 다시 학습하는 계획을 적는다"]', 20),
    ('JUDGE', '절차의 개선안을 냈는가', NULL, '["접수 번호는 남기고 전화번호만 가리도록 규칙을 고친다", "검출을 기준의 모든 항목에 대해 하도록 보고 양식을 고친다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '스팸 문의 자동 분류 기준값 재검토',
    '■ 상황
하루 문의 1만 건을 받는 직원 88명 규모의 통신 요금 비교 서비스 회사입니다. 스팸 문의를 걸러내는 분류 모델을 넣은 뒤 정상 문의가 스팸함에 들어가 답변을 못 받았다는 항의가 2주 동안 53건 들어왔습니다. 담당 팀이 기준값을 다시 보려고 아래 자료를 모았습니다.

■ 자료 1. 운영 중 분류 결과 집계
[spam-filter 6월 2주 하루 평균, 기준값 0.5]

실제 종류 | 문의 수 | 스팸으로 분류된 수
정상 문의 | 9,000 | 450
스팸 문의 | 1,000 | 880

■ 자료 2. 기준값 실험 문서
[기준값 실험, 2026-04 같은 데이터로 측정]

기준값 | 정상인데 스팸으로 분류 | 스팸인데 놓침
0.5 | 450 | 120
0.7 | 90 | 260
0.9 | 18 | 540
권장: 0.7

■ 자료 3. 분류 모델 배포 설정
# spam-filter/serve.yml (2026-05-30 배포)
model: spam-clf-v3
threshold: 0.5
action-on-spam: move_to_spam_box
notify-user: false

■ 자료 4. 문의 처리 정책
[문의 처리 정책]

- 정상 문의가 스팸으로 분류되는 비율은 2% 이하여야 합니다.
- 스팸을 놓치는 비율은 30% 이하면 됩니다. 놓친 스팸은 상담원이 직접 지웁니다.
- 스팸함으로 옮긴 문의는 7일 뒤 자동으로 지워집니다.

■ 자료 5. 배포 승인 메모
[배포 승인 메모]

- 스팸을 최대한 많이 걸러 달라는 상담팀 요청으로 기준값을 낮게 잡았습니다.
- 정상 문의가 스팸으로 분류되는 비율은 1%라고 보고받았습니다.
- 승인: 운영 책임자 백승우',
    '자료를 검토해 정상 문의가 스팸함에 들어가는 문제를 비율 계산으로 설명하고, 기준값을 어떻게 바꿀지와 이미 스팸함에 들어간 문의의 처리 방안을 기술 보고서로 작성하세요.',
    '- 배포된 기준값이 실험 문서의 권장 값보다 낮아 정상 문의가 스팸으로 많이 분류됩니다. (자료: "threshold: 0.5")
- 정상 문의 가운데 스팸으로 분류되는 비율이 정책의 상한을 넘습니다. (자료: "정상 문의 | 9,000 | 450")
- 승인 때 보고된 비율은 권장 기준값일 때의 수치라 실제 배포 값과 맞지 않습니다. (자료: "- 정상 문의가 스팸으로 분류되는 비율은 1%라고 보고받았습니다.")',
    '450 / 9,000 = 5%
450 / 9,000 > 2%
90 / 9,000 = 1%
260 / 1,000 < 30%
1,000 - 880 = 120',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '스팸 문의 자동 분류 기준값 재검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '분류 결과 집계에서 정상인데 스팸으로 분류된 하루 평균 문의 수를 찾았는가', '450', NULL, 15),
    ('FIND', '실험 문서에서 권장 기준값일 때 놓치는 스팸 수를 찾았는가', '260', NULL, 15),
    ('JUDGE', '문제를 비율 계산으로 설명했는가', NULL, '["정상 문의가 스팸으로 분류되는 비율을 계산한다", "그 비율이 정책의 상한을 넘는다는 점을 보인다", "배포 설정의 기준값과 실험 문서의 권장 값을 나란히 인용한다"]', 25),
    ('JUDGE', '기준값을 어떻게 바꿀지 근거를 들어 제안했는가', NULL, '["권장 기준값에서 두 가지 비율이 모두 정책 안인지 계산한다", "스팸을 더 놓치게 되는 점을 상담팀에 어떻게 설명할지 적는다"]', 20),
    ('JUDGE', '승인 과정의 빈틈을 짚었는가', NULL, '["승인 메모의 비율이 어느 기준값의 수치인지 밝힌다", "배포 값으로 다시 확인하지 않았다는 점을 적는다"]', 10),
    ('JUDGE', '이미 스팸함에 들어간 문의의 처리 방안을 냈는가', NULL, '["자동으로 지워지기 전에 정상 문의를 되찾는 방법을 적는다", "고객에게 알리지 않는 설정을 어떻게 할지 판단한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '사내 문서 검색 답변 누락 원인과 색인 범위 점검',
    '■ 상황
직원 400명이 쓰는 사내 문서 질의응답 도구를 운영하는 직원 130명 규모의 제조 회사 정보팀입니다. 분명히 있는 규정인데 도구가 찾지 못한다는 제보가 이번 달에 37건 들어왔습니다. 정보팀은 문서를 잘라 색인하는 과정을 의심하고 아래 자료를 모았습니다.

■ 자료 1. 색인 작업 결과 요약
[doc-indexer 2026-06-01 실행 결과]

항목 | 값
원본 문서 수 | 8,400
색인 완료 문서 수 | 7,150
상태 | SUCCESS

■ 자료 2. 색인 작업 오류 로그
[doc-indexer 오류 로그 요약]

02:14:08 WARN embed.skip doc=HR-2024-118 reason=input_too_long tokens=3,912
02:14:09 WARN embed.skip doc=SAFE-2025-031 reason=input_too_long tokens=3,655
03:40:00 INFO summary skipped=1,250 reason=input_too_long

■ 자료 3. 색인 작업 설정
# doc-indexer/config.yml (2026-05-25 수정)
chunk:
  size-tokens: 4,000
  overlap-tokens: 200
embedding:
  model: embed-small
  max-input-tokens: 2,048
on-error: skip

■ 자료 4. 정보팀 월간 보고
[6월 정보팀 월간 보고]

- 사내 문서 색인 완료율: 100%
- 색인 작업은 매월 1일 정상 종료되었습니다.
- 답변을 찾지 못한다는 제보는 질문 표현의 문제로 보고 안내문을 준비 중입니다.

■ 자료 5. 5월 25일 변경 메모
[변경 메모]

- 긴 규정이 여러 조각으로 나뉘어 답변이 끊긴다는 의견이 있어 조각 크기를 키웠습니다.
- 변경 전 조각 크기는 1,000이었습니다.
- 변경 뒤 색인 건수 확인은 하지 않았습니다.',
    '자료를 검토해 도구가 규정을 찾지 못하는 원인을 숫자로 설명하고, 월간 보고를 어떻게 바로잡을지와 색인 설정의 개선안을 기술 보고서로 작성하세요.',
    '- 조각 크기가 임베딩 모델이 받을 수 있는 입력 길이보다 커서 긴 조각이 통째로 건너뛰어졌습니다. (자료: "size-tokens: 4,000")
- 건너뛴 문서 수가 원본과 색인 완료 문서 수의 차이와 같습니다. (자료: "03:40:00 INFO summary skipped=1,250 reason=input_too_long")
- 작업이 성공 상태로 끝났다는 것만 보고 완료율을 적어 빠진 문서가 드러나지 않았습니다. (자료: "- 사내 문서 색인 완료율: 100%")',
    '8,400 - 7,150 = 1,250
7,150 / 8,400 < 100%
4,000 > 2,048
3,912 > 2,048
1,000 < 2,048',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '사내 문서 검색 답변 누락 원인과 색인 범위 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '색인 작업 결과에서 색인 완료 문서 수를 찾았는가', '7,150', NULL, 15),
    ('FIND', '색인 작업 설정에서 임베딩 모델의 최대 입력 길이 값을 찾았는가', '2,048', NULL, 15),
    ('JUDGE', '규정을 찾지 못하는 원인을 숫자로 설명했는가', NULL, '["원본 문서 수와 색인 완료 문서 수의 차이를 계산한다", "그 차이가 오류 로그의 건너뛴 문서 수와 같다는 점을 보인다", "조각 크기와 임베딩 최대 입력 길이를 견준다"]', 25),
    ('JUDGE', '월간 보고를 어떻게 바로잡을지 정했는가', NULL, '["완료율을 실제 색인 건수로 다시 계산한다", "제보의 원인을 질문 표현으로 본 해석을 고친다"]', 15),
    ('JUDGE', '색인 설정의 개선안을 냈는가', NULL, '["조각 크기를 임베딩 입력 길이 안으로 줄이는 안을 낸다", "긴 규정의 답변이 끊기는 문제를 다른 방법으로 푸는 안을 적는다", "오류가 나면 건너뛰고 성공으로 끝나는 설정을 고친다"]', 20),
    ('JUDGE', '빠진 문서의 처리 계획을 세웠는가', NULL, '["건너뛴 문서를 다시 색인한다", "다시 색인한 뒤 건수를 확인하는 절차를 둔다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', 'AI 고객 리뷰 자동 요약 서비스의 요약 누락 건수 증가 원인 분석',
    '■ 상황
직원 62명이 일하는 생활용품 온라인 쇼핑몰에서 고객 리뷰를 모아 자동 요약을 만들어 상품 상세 페이지에 올리는 서비스를 운영합니다. 지난주부터 요약 글자 수가 기준보다 짧아지거나 문장이 중간에 끊기는 사례가 늘면서 운영팀에 문의가 들어왔습니다. 담당 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 요약 생성 로그
2026-03-09 14:22:07 INFO summary.gen product=P-8841 reviews=1,204 tokens_in=9,632 tokens_out=512 lang=ko status=completed
2026-03-09 14:22:07 INFO summary.gen product=P-8841 reviews=1,204 tokens_in=9,632 tokens_out=512 lang=ko status=completed
2026-03-09 15:03:41 WARN summary.gen product=P-2917 reviews=38 tokens_in=412 tokens_out=512 lang=ko status=completed
2026-03-09 16:10:55 ERROR summary.gen product=P-3302 reviews=2,914 tokens_in=18,776 tokens_out=0 lang=en status=failed
2026-03-09 17:31:12 INFO summary.gen product=P-5520 reviews=1,043 tokens_in=8,120 tokens_out=512 lang=ko status=completed

■ 자료 2. 요약 생성 설정 파일
# summary-service/application.yml (3월 배포본)
summary:
  model: review-summarizer-v2
  max-input-tokens: 8192
  max-output-tokens: 512
  min-review-count: 50
  language: ko
  fallback-language: en

■ 자료 3. 운영팀 메일
보낸 사람: 운영팀 정현우
받는 사람: 데이터팀
제목: 3월 1주 요약 생성 실패 건수 확인 요청

안녕하세요, 운영팀 정현우입니다.
3월 1주에 요약 생성이 실패한 건수가 62건으로 집계되었습니다.
평소 주 15건 수준이었던 것과 비교해 늘었습니다.
생성된 요약의 평균 글자수가 900자에서 620자로 줄어든 점도 확인 부탁드립니다.
실패 로그를 보면 입력 토큰이 기준을 넘은 사례가 있는 것으로 보입니다.

■ 자료 4. 모델 서비스 상태 페이지
[2026-03-09] review-summarizer-v2 API
입력 컨텍스트: 8,192 토큰 (최대)
출력 한도: 512 토큰
서빙 GPU: A100 2장
백업 모델: not configured',
    '자료를 검토해 요약 품질이 달라진 원인을 정리하고, 오늘 할 조치와 재발을 막는 개선안을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 설정 파일의 입력 토큰 한도가 상태 페이지의 값과 같은 8,192로 맞춰져 있어, 리뷰가 많은 상품은 입력이 한도를 넘을 수 있습니다. (자료: "max-input-tokens: 8192")
- 리뷰가 50개 미만인 상품도 요약 대상이 된다는 뜻으로, 운영 메일의 실패 건수와 별개로 짧은 요약이 나오는 이유를 설명할 수 있습니다. (자료: "min-review-count: 50")',
    '9,632 > 8,192
18,776 > 8,192
512 * 3 = 1,536',
    120, 65
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = 'AI 고객 리뷰 자동 요약 서비스의 요약 누락 건수 증가 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '설정 파일에서 입력 한도를 확인해 보았는가', '8192', NULL, 35),
    ('JUDGE', '요약 품질 저하 원인을 자료 근거로 설명했는가', NULL, '["입력 토큰이 한도를 넘은 사례를 로그에서 인용한다", "출력 한도가 512로 고정된 점을 근거로 설명한다"]', 35),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["입력 토큰 한도 초과 사례를 먼저 처리할 일로 제시한다", "백업 모델이 설정되어 있지 않은 점을 개선안으로 제시한다"]', 30)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', 'AI 상담 분류 모델의 신규 문의 오분류 급증 원인 분석',
    '■ 상황
직원 62명이 일하는 이커머스 상담 자동화 회사입니다. 고객 문의를 12개 부서로 나누는 분류 모델을 매주 다시 학습해 배포합니다. 지난주부터 환불·교환 문의가 ''일반 문의''로 잘못 분류되는 건이 늘었다는 담당자 보고가 들어왔습니다. 데이터팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 분류기 오분류 집계
[3월 1주~2주, 데이터팀 집계]

기간 | 전체 문의 | 일반 문의 처리 | 환불·교환 문의 | 오분류 보고 건수
3월 1주 | 4,820 | 3,915 | 905 | 63
3월 2주 | 5,140 | 4,072 | 1,068 | 148
합계 | 9,960 | 7,987 | 1,973 | 211

■ 자료 2. 모델 배포 로그
[model-registry deploy.log]
2026-03-09 02:14:37 INFO deploy start version=v3.4.1 base=ko-simse-distil-base
2026-03-09 02:14:38 INFO dataset load train=52,400 eval=6,100 new_labels=3
2026-03-09 02:31:05 INFO train epoch=8 lr=3e-5 batch=64
2026-03-09 02:48:52 INFO eval accuracy=0.913 f1_macro=0.742
2026-03-09 02:52:19 INFO deploy target=consult-classifier-prod version=v3.4.1
2026-03-09 03:05:44 INFO traffic shift 10% version=v3.4.1
2026-03-09 03:23:11 WARN rollback trigger threshold=accuracy_below_0.85 current=0.83
2026-03-09 03:25:02 INFO rollback done version=v3.3.6

■ 자료 3. 라벨링 지침 개정 메일
보낸 사람: 데이터팀 정하늘
받는 사람: 상담운영팀 김도현
제목: [알림] 라벨 지침 v3 개정 내용

김도현님, 3월 9일부터 적용하는 라벨 지침을 개정해 보냅니다.
1. ''환불/교환'' 카테고리는 기존 ''상품 불만'' 하위 라벨을 분리합니다.
2. ''배송 지연''과 ''입금 확인''은 기존에 ''일반 문의''로 처리했으나, 이제 별도 라벨로 분리합니다.
3. 신규 라벨 3개(취소, 입금 확인, 재입고)는 학습 데이터에 포함하지 않습니다.

개정된 지침 문서는 사내 위키에 업로드했습니다.

■ 자료 4. 평가 데이터셋 구성표
[평가 데이터셋 v3, 2026-03-08 작성]

카테고리 | 건수 | 비고
상품 불만 | 1,240 | 기존 라벨 유지
배송 문의 | 980 | 기존 라벨 유지
환불·교환 | 760 | 라벨 분리 후 재라벨링
기타 문의 | 540 | 기존 라벨 유지
합계 | 3,520 | 전체 문의의 7.2% 샘플링',
    '자료를 검토해 오분류가 늘어난 원인을 정리하고, 오늘 할 조치와 우선순위를 보고서 한 쪽으로 제출하세요.',
    '- 지침에서 분리한 신규 라벨을 학습 데이터에서 뺐다는 뜻이라, 분류기가 해당 문의를 기존 라벨로 밀어 넣을 수 있습니다. (자료: "3. 신규 라벨 3개(취소, 입금 확인, 재입고)는 학습 데이터에 포함하지 않습니다.")
- 전체 정확도는 높아 보이지만 카테고리별 균형 지표는 낮아, 특정 카테고리가 다른 카테고리에 밀리고 있음을 보여줍니다. (자료: "2026-03-09 02:48:52 INFO eval accuracy=0.913 f1_macro=0.742")',
    '905 + 1,068 = 1,973
63 + 148 = 211
0.913 != 0.742',
    120, 65
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = 'AI 상담 분류 모델의 신규 문의 오분류 급증 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배포 로그에서 롤백을 유발한 지표를 찾았는가', '0.83', NULL, 20),
    ('FIND', '평가 데이터셋에서 라벨을 다시 만든 카테고리 수를 찾았는가', '760', NULL, 20),
    ('JUDGE', '오분류가 늘어난 원인을 자료 근거로 설명했는가', NULL, '["라벨 지침 개정으로 카테고리가 분리된 시점과 배포 시각을 대조한다", "정확도와 카테고리 균형 지표를 함께 인용한다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["롤백 이후 버전을 어떤 상태로 둘지 제시한다", "신규 라벨을 학습 데이터에 넣을지 판단한 근거를 적는다"]', 20),
    ('JUDGE', '재발 막을 확인 방법을 제시했는가', NULL, '["카테고리별 오분류 건수를 다시 집계할 시점을 적는다", "평가 데이터셋 구성과 실제 유입 문의 분포를 비교한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', 'AI 상품 태그 자동 생성 서비스의 라벨 누락과 중복 지급 원인 분석',
    '■ 상황
셀러 3만 곳이 쓰는 이커머스 상품 태그 자동 생성 서비스 ''태그노트''를 운영하는 회사입니다. 직원 62명이 일하며, 매일 밤 상품 이미지와 설명 텍스트를 읽어 셀러별 태그 30개씩 생성해 서빙합니다. 지난주부터 생성된 태그가 본래 개수보다 적다는 제보가 들어왔고, 같은 기간 GPU 사용 비용도 함께 올랐습니다. 운영팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 태그 생성 배치 로그
[2026-03-09 night-batch 실행 로그]
2026-03-09 23:04:11 INFO batch.start job=tag-gen inputs=1,240 images=3,720,000
2026-03-09 23:04:12 WARN label.map missing=tag-v3.2 keys=41 loaded=38
2026-03-09 23:15:33 INFO batch.done job=tag-gen done=1,187 failed=53 empty_tags=91,204
2026-03-09 23:15:33 INFO cost.gpu cluster=kla5 gpu=640h pricePerUnit=2,100 won unit=640 currency=KRW amount=1,344,000
2026-03-09 23:15:34 INFO batch.done job=tag-gen done=1,187 empty_tags=91,204

■ 자료 2. 라벨 매핑 파일
# tag-label-map.yml (2026-03-05 배포, 태그 서비스 v3.2)
version: 3.2
labels:
  - shoes
  - sneakers
  - boots
  - bags
  - wallets
  - belts
  - hats
  - scarves
  - gloves
  - jackets
  - coats
  - dresses
  - skirts
  - pants
  - jeans
  - shirts
  - socks
  - sneakers_low
  - sneakers_high
  - boots_winter
  - bags_tote
  - bags_backpack
  - bags_clutch
  - bags_shoulder
  - belts_leather
  - belts_cloth
  - hats_beanie
  - hats_cap
  - scarves_knit
  - gloves_leather
  - jackets_denim
  - coats_wool
  - dresses_floral
  - skirts_pleated
  - jeans_slim
  - shirts_linen
  - socks_cotton
  - shoes_loafer
  - boots_riding
  - bags_mini
  - belts_woven
  - hats_bucket
  - scarves_silk
  - gloves_wo

■ 자료 3. 운영팀 메일
보낸 사람: 운영팀 정하늘
받는 사람: 태그 서비스 개발팀
제목: 3월 1주 태그 생성 결과 확인 요청

안녕하세요, 운영팀입니다.
3월 1주 배치에서 생성된 태그가 예전보다 적다는 제보를 받았습니다.
셀러 A사 문의: "지난주에는 카테고리 12개를 받았는데 이번 주에는 9개만 왔습니다."
GPU 사용량은 3월 1주에 1,344,000원으로 집계되었습니다.
라벨 매핑 파일이 최근 바뀌었다던데 확인 부탁드립니다.

■ 자료 4. GPU 사용량 집계 표
[3월 1주 GPU 사용량, 운영팀 집계]

날짜 | 작업 | GPU(시간) | 금액(원)
3/5 | 태그 생성 v3.1 | 620 | 1,302,000
3/6 | 태그 생성 v3.1 | 598 | 1,255,800
3/7 | 태그 생성 v3.2 | 640 | 1,344,000
3/8 | 태그 생성 v3.2 | 615 | 1,291,500
합계 | | 2,473 | 5,193,300',
    '자료를 검토해 태그가 적게 생성된 원인을 정리하고, 오늘 할 조치와 재발 방지 계획을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 라벨 매핑 파일에 41개 키가 있는데 실제로는 38개만 읽혔다는 뜻으로, 매핑 파일과 서비스 코드의 라벨 개수가 맞지 않습니다. (자료: "WARN label.map missing=tag-v3.2 keys=41 loaded=38")
- 빈 태그가 9만 개나 발생해 생성 실패와 무관하게 라벨 누락이 대규모로 일어났음을 보여줍니다. (자료: "empty_tags=91,204")',
    '38 != 41
620 + 598 + 640 + 615 = 2,473
640 * 2,100 = 1,344,000
91,204 > 53',
    120, 68
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = 'AI 상품 태그 자동 생성 서비스의 라벨 누락과 중복 지급 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배치 로그에서 라벨 매핑이 제대로 읽히지 않은 흔적을 찾았는가', '38', NULL, 25),
    ('FIND', '빈 태그가 발생한 건수를 로그에서 찾았는가', '91,204', NULL, 20),
    ('JUDGE', '태그가 적게 생성된 원인을 자료 근거로 설명했는가', NULL, '["라벨 매핑 파일의 키 개수와 로그에 읽힌 개수가 다름을 지적한다", "빈 태그 건수를 인용해 손실이 규모 있게 일어났음을 설명한다", "배치 실패 53건과 빈 태그 건수를 구분해 각각 원인을 적는다"]', 20),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["라벨 매핑 파일과 서비스 코드의 라벨 목록을 맞추는 일을 먼저 제시한다", "빈 태그가 나온 셀러에 어떤 조치를 취할지 적는다"]', 20),
    ('JUDGE', '재발 방지와 이후 계획을 제시했는가', NULL, '["배포 전 라벨 개수를 자동 확인하는 방법을 적는다", "배치 완료 후 빈 태그 건수를 모니터링할 시점을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', 'AI 문서 요약 서비스의 토큰 한도 초과 실패 분석',
    '■ 상황
직원 60명이 일하는 기업용 문서 요약 서비스 회사입니다. 지난달부터 분량이 긴 문서를 넣으면 요약이 중간에 끊기는 실패가 늘고, 고객사 문의가 들어왔습니다. 운영팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 요약 요청 실패 로그
2026-03-11 09:14:22 WARN summarize.fail doc=DOC-8841 inputTokens=6,120 limit=4,096 reason=context_length_exceeded
2026-03-11 09:31:07 WARN summarize.fail doc=DOC-8842 inputTokens=5,480 limit=4,096 reason=context_length_exceeded
2026-03-11 10:02:55 INFO summarize.ok doc=DOC-8843 inputTokens=3,910 limit=4,096
2026-03-11 10:18:44 WARN summarize.fail doc=DOC-8845 inputTokens=7,205 limit=4,096 reason=context_length_exceeded
2026-03-11 11:05:19 WARN summarize.fail doc=DOC-8846 inputTokens=4,302 limit=4,096 reason=context_length_exceeded

■ 자료 2. 요약 서비스 설정 파일
# summarize-service/config.yaml (3월 배포본)
summarize:
  model: ko-summary-large
  max-input-tokens: 4096
  chunk-size-tokens: 3200
  overlap-tokens: 200
  max-output-tokens: 1024

■ 자료 3. 고객사별 문서 분량 집계
[3월 1주 고객사별 요약 요청, 운영팀 집계]

고객사 | 요청 문서 수 | 평균 원문 토큰 | 실패 건수
A상사 | 128 | 3,450 | 6
B물산 | 96 | 4,820 | 31
C유통 | 74 | 2,980 | 3
합계 | 298 | - | 40

■ 자료 4. 운영팀 회의록
일시: 2026-03-12 14:00
참석: 운영팀 3명, 개발팀 2명

- 실패 건수는 3월 1주에 40건이라고 보고되었습니다.
- 토큰 한도를 올릴지, 문서를 나눠서 보낼지를 논의했습니다.
- 분할 시 중복 내용이 몇 % 생기는지 확인하라는 의견이 있었습니다.
- 다음 주에 고객사별 실패 현황을 다시 공유하기로 했습니다.',
    '자료를 검토해 요약 실패가 늘어난 원인을 정리하고, 오늘 할 조치와 재발 방지 방법을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 설정 파일의 입력 토큰 한도보다 요청이 커서 실패했다는 뜻으로, 한도를 올리면 해결될 수 있는 문제임을 보여줍니다. (자료: "inputTokens=6,120 limit=4,096")
- 분할 기준이 3,200 토큰인데 실패한 문서의 원문 길이가 이를 넘는 경우가 많아, 분할 설정과 한도 사이의 관계가 원인 분석의 핵심입니다. (자료: "chunk-size-tokens: 3200")',
    '3,200 + 200 = 3,400
6,120 != 4,096
7,205 > 4,096',
    120, 65
  FROM tbl_field f
  WHERE f.field_name = 'AI'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = 'AI 문서 요약 서비스의 토큰 한도 초과 실패 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '요약 요청 설정에서 원인이 되는 값을 찾았는가', '4096', NULL, 20),
    ('FIND', '3월 1주 실패 건수를 집계 표에서 찾았는가', '40', NULL, 20),
    ('JUDGE', '실패가 늘어난 원인을 자료 근거로 설명했는가', NULL, '["설정 파일의 입력 토큰 한도와 실패한 문서의 원문 길이를 함께 인용한다", "고객사별 평균 토큰과 실패 건수의 관계를 비교해 설명한다", "분할 기준 값이 한도와 어떻게 다른지 짚는다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["한도를 올리거나 분할 기준을 낮추는 방법 중 하나를 먼저 제시한다", "고객사별로 적용 방식을 다르게 둘지 판단한 근거를 적는다"]', 20),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["실패 건수를 다시 집계할 시점을 적는다", "분할 시 중복 내용을 어떻게 셀지 기준을 정한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== DevOps / 초급 (6개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '배포 되돌리기 소요 시간 목표 점검',
    '■ 상황
직원 38명이 일하는 음식점 대기 예약 서비스 회사입니다. 지난 금요일 저녁 배포에서 오류가 나 이전 버전으로 되돌렸는데, 저녁 영업 시간 내내 예약이 막혔다는 가맹점 항의가 31건 들어왔습니다. 인프라 담당자가 되돌리기에 걸린 시간을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 배포 되돌리기 경과 기록
[2026-06-12 배포 되돌리기 경과]

시각 | 일 | 배포 완료 뒤 지난 시간(분)
18:02 | 새 버전 배포 완료 | 0
18:10 | 예약 오류 신고 접수 | 8
18:25 | 되돌리기 결정 | 23
19:07 | 이전 버전 복구 완료 | 65

■ 자료 2. 장애 보고서 초안
[2026-06-12 장애 보고서 초안]

- 장애 시간: 15분
- 되돌리기는 목표 시간 안에 마쳤습니다.
- 추가 조치는 필요 없습니다.

■ 자료 3. 배포 운영 목표
[배포 운영 목표]

- 오류 신고를 받은 뒤 30분 안에 이전 버전으로 되돌립니다.
- 장애 시간은 오류가 시작된 때부터 복구가 끝난 때까지로 셉니다.
- 목표를 넘기면 원인을 분석해 보고합니다.',
    '자료를 검토해 장애 보고서 초안의 장애 시간이 운영 목표의 기준대로 계산되었는지 확인하고, 보고서를 어떻게 고칠지 정리한 글을 작성하세요.',
    '- 오류 신고부터 복구까지 57분이 걸려 목표 시간을 넘겼습니다. (자료: "19:07 | 이전 버전 복구 완료 | 65")
- 초안의 장애 시간은 신고를 받은 때부터 되돌리기를 결정한 때까지만 센 값입니다. (자료: "- 장애 시간: 15분")',
    '65 - 8 = 57
57 > 30
23 - 8 = 15
65 != 15',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '배포 되돌리기 소요 시간 목표 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '경과 기록에서 이전 버전 복구가 끝난 시각을 찾았는가', '19:07', NULL, 25),
    ('JUDGE', '장애 시간이 기준대로 계산되었는지 확인했는가', NULL, '["오류가 시작된 때부터 복구가 끝난 때까지의 시간을 계산한다", "초안의 값이 어느 구간만 센 것인지 밝힌다"]', 30),
    ('JUDGE', '목표를 지켰는지 판단했는가', NULL, '["신고부터 복구까지 걸린 시간을 목표와 견준다", "목표를 넘겼으므로 원인 분석이 필요하다고 적는다"]', 25),
    ('JUDGE', '보고서를 어떻게 고칠지 정리했는가', NULL, '["장애 시간을 바로잡는다", "되돌리기 결정 뒤 복구까지 오래 걸린 구간을 따로 짚는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '서버 디스크 사용량 경고와 증설 요청서 검토',
    '■ 상황
직원 25명이 일하는 사진 인화 주문 서비스 회사입니다. 사진 저장 서버의 디스크가 곧 가득 찬다는 경고가 떠서 디스크 증설 요청서가 올라왔습니다. 인프라 담당자가 요청서의 계산을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 사진 저장 서버 디스크 현황
[photo-store 디스크 현황, 2026-06-12]

항목 | 값
전체 용량(GB) | 2,000
사용 중인 용량(GB) | 1,700
최근 30일 동안 늘어난 용량(GB) | 150

■ 자료 2. 디스크 증설 요청서
[디스크 증설 요청서]

- 남은 용량: 300GB
- 하루에 15GB씩 늘어 20일 뒤 가득 찹니다.
- 긴급 증설을 요청합니다.

■ 자료 3. 용량 관리 기준
[용량 관리 기준]

- 남은 용량으로 버틸 수 있는 기간이 30일에 못 미치면 긴급 증설합니다.
- 30일 이상이면 정기 증설 일정에 넣습니다.
- 하루 증가량은 최근 30일의 증가량을 30으로 나눠 구합니다.',
    '자료를 검토해 증설 요청서의 계산이 현황과 맞는지 확인하고, 긴급 증설이 필요한지 판단한 글을 작성하세요.',
    '- 요청서의 하루 증가량이 현황으로 계산한 값의 세 배입니다. (자료: "- 하루에 15GB씩 늘어 20일 뒤 가득 찹니다.")',
    '2,000 - 1,700 = 300
150 / 30 = 5
300 / 5 = 60
60 > 30
300 / 15 = 20',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '서버 디스크 사용량 경고와 증설 요청서 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '현황에서 최근 30일 동안 늘어난 용량을 찾았는가', '150', NULL, 25),
    ('JUDGE', '요청서의 계산이 현황과 맞는지 확인했는가', NULL, '["최근 30일 증가량을 30으로 나눠 하루 증가량을 구한다", "요청서의 하루 증가량과 다름을 짚는다", "남은 용량으로 버틸 수 있는 기간을 다시 계산한다"]', 30),
    ('JUDGE', '긴급 증설이 필요한지 판단했는가', NULL, '["다시 계산한 기간을 기준의 30일과 견준다", "정기 증설 일정에 넣자는 판단을 적는다"]', 25),
    ('JUDGE', '요청서를 어떻게 고칠지 적었는가', NULL, '["계산 근거를 현황의 숫자로 적게 한다", "증가량이 갑자기 늘 때를 대비한 확인 주기를 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '서버 과부하 경보가 울리지 않은 원인 점검',
    '■ 상황
직원 31명이 일하는 온라인 모의고사 서비스 회사입니다. 지난 일요일 모의고사 시간에 서버가 40분 동안 느려졌는데 당직자에게 경보가 오지 않았습니다. 인프라 담당자가 경보 설정을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 경보 규칙 설정
# monitoring/alerts.yml (2026-05-03 수정)
- name: exam-api-cpu-high
  metric: cpu-usage
  threshold: 95%
  duration-minutes: 10
  notify: on-call

■ 자료 2. 모의고사 시간 서버 상태 기록
[exam-api 서버 상태, 2026-06-14]

시각 | 처리 장치 사용률 | 평균 응답 시간(초)
13:50 | 42% | 0.3
14:00 | 91% | 4.8
14:20 | 91% | 5.1
14:40 | 55% | 0.4

■ 자료 3. 경보 운영 기준
[경보 운영 기준]

- 처리 장치 사용률이 80%를 넘어 10분 이상 이어지면 당직자에게 알립니다.
- 경보 기준을 바꿀 때는 운영 기준을 먼저 고칩니다.
- 시험 시간에는 응답 시간 경보도 함께 켭니다.',
    '자료를 검토해 경보가 울리지 않은 원인을 정리하고, 경보 설정을 어떻게 고칠지 적은 보고서를 작성하세요.',
    '- 경보 기준이 운영 기준보다 높게 설정되어 사용률이 높았는데도 경보가 울리지 않았습니다. (자료: "threshold: 95%")
- 사용률이 운영 기준은 넘고 설정된 기준에는 못 미친 채로 40분 동안 이어졌습니다. (자료: "14:00 | 91% | 4.8")',
    '95% != 80%
91% > 80%
91% < 95%',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '서버 과부하 경보가 울리지 않은 원인 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '경보 규칙 설정에 적힌 사용률 기준 값을 찾았는가', '95', NULL, 25),
    ('JUDGE', '경보가 울리지 않은 원인을 자료 근거로 설명했는가', NULL, '["설정의 기준과 운영 기준의 값을 나란히 인용한다", "장애 때의 사용률이 두 값 사이에 있었다는 점을 보인다"]', 30),
    ('JUDGE', '경보 설정을 어떻게 고칠지 정했는가', NULL, '["기준을 운영 기준 값으로 맞춘다", "시험 시간의 응답 시간 경보도 켠다"]', 25),
    ('JUDGE', '재발 방지 방법을 적었는가', NULL, '["경보 기준을 바꿀 때 운영 기준을 먼저 고치는 절차를 지키게 한다", "설정과 기준을 정기적으로 대조한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '배포 승인서와 실제 배포 변경 건수 대조',
    '■ 상황
직원 37명이 일하는 학원 관리 프로그램 회사입니다. 지난주 배포 뒤 수강료 계산이 틀리게 나오는 오류가 생겼는데, 원인이 된 변경은 배포 전 검토를 거치지 않은 것으로 보입니다. 인프라 담당자가 배포 기록을 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 배포 포함 변경 목록 요약
[v3.8 배포 포함 변경 목록, 저장소 기록 기준]

구분 | 건수
기능 추가 | 11
오류 수정 | 9
설정 변경 | 3
배포에 포함된 변경 합계 | 23

■ 자료 2. 배포 승인서
[v3.8 배포 승인서, 2026-06-08]

- 검토한 변경: 18건
- 검토 결과: 모두 통과
- 승인: 개발 책임자 엄태윤
- 비고: 승인서 작성 뒤 추가된 변경은 다시 검토를 받습니다.

■ 자료 3. 배포 절차 기준
[배포 절차 기준]

- 배포에 포함되는 모든 변경은 승인서에 올려 검토를 받습니다.
- 승인서의 건수와 배포에 포함된 변경 건수가 같아야 배포합니다.
- 건수가 다르면 배포를 미루고 빠진 변경을 검토합니다.',
    '자료를 검토해 검토를 거치지 않고 배포된 변경이 있는지 확인하고, 지금 할 조치와 절차에서 고칠 점을 정리한 글을 작성하세요.',
    '- 승인서의 검토 건수가 실제로 배포에 포함된 변경 건수보다 5건 적습니다. (자료: "- 검토한 변경: 18건")',
    '11 + 9 + 3 = 23
23 != 18
23 - 18 = 5',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '배포 승인서와 실제 배포 변경 건수 대조')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배포 승인서에 적힌 검토한 변경 건수를 찾았는가', '18', NULL, 25),
    ('JUDGE', '검토를 거치지 않은 변경이 있는지 확인했는가', NULL, '["배포에 포함된 변경 합계와 승인서의 검토 건수를 견준다", "검토를 받지 않은 변경이 몇 건인지 계산한다"]', 30),
    ('JUDGE', '지금 할 조치를 정했는가', NULL, '["검토를 받지 않은 변경이 무엇인지 찾아 검토한다", "수강료 계산 오류와 관련된 변경인지 확인한다"]', 25),
    ('JUDGE', '절차에서 고칠 점을 제안했는가', NULL, '["건수가 다르면 배포를 미룬다는 기준이 지켜지지 않은 점을 짚는다", "건수를 자동으로 대조하는 방법을 제안한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '인증서 자동 갱신 주기 설정 점검',
    '■ 상황
직원 34명이 일하는 온라인 꽃꽂이 강의 회사입니다. 지난달 강의 사이트의 보안 인증서가 만료되어 접속 경고가 6시간 동안 떴습니다. 자동 갱신을 걸어 두었는데도 만료된 이유를 찾으려고 인프라 담당자가 아래 자료를 모았습니다.

■ 자료 1. 인증서 자동 갱신 작업 설정
# cert-renew/job.yml (2026-01-12 등록)
domain: class.example.co.kr
renew-interval-days: 97
notify-email: infra@example.co.kr
on-failure: ignore

■ 자료 2. 인증서 발급 기록
[class.example.co.kr 인증서 발급 기록]

발급일 | 만료일 | 유효 기간(일)
2026-01-12 | 2026-04-12 | 90
2026-04-19 | 2026-07-18 | 90

■ 자료 3. 인증서 관리 기준
[인증서 관리 기준]

- 인증서는 만료 30일 전에 갱신합니다.
- 자동 갱신 주기는 유효 기간보다 짧게 잡습니다.
- 갱신에 실패하면 담당자에게 바로 알립니다.',
    '자료를 검토해 자동 갱신을 걸어 두었는데도 인증서가 만료된 원인을 정리하고, 설정을 어떻게 고칠지 적은 보고서를 작성하세요.',
    '- 갱신 주기가 인증서 유효 기간보다 길어 갱신 전에 인증서가 먼저 만료됩니다. (자료: "renew-interval-days: 97")
- 두 번째 발급일이 첫 인증서 만료일보다 뒤여서 그 사이에 접속 경고가 떴습니다. (자료: "2026-04-19 | 2026-07-18 | 90")',
    '97 > 90
97 - 90 = 7
90 - 30 = 60
97 != 60',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '인증서 자동 갱신 주기 설정 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '갱신 작업 설정에 적힌 갱신 주기 값을 찾았는가', '97', NULL, 25),
    ('JUDGE', '인증서가 만료된 원인을 자료 근거로 설명했는가', NULL, '["갱신 주기와 인증서 유효 기간을 견준다", "발급 기록에서 만료일과 다음 발급일 사이가 비었다는 점을 든다"]', 30),
    ('JUDGE', '설정을 어떻게 고칠지 정했는가', NULL, '["관리 기준에 맞는 갱신 주기를 계산해 제시한다", "갱신 실패를 무시하는 설정을 알림으로 바꾼다"]', 25),
    ('JUDGE', '다음 만료 전에 확인할 일을 적었는가', NULL, '["지금 인증서의 만료일 전에 갱신이 도는지 확인한다", "만료가 가까워지면 알리는 장치를 따로 둔다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '로그 서버 디스크 부족 경보 원인 점검',
    '■ 상황
직원 27명이 일하는 온라인 서점 회사입니다. 지난 주말 로그를 모으는 서버의 디스크가 가득 차 로그 수집이 4시간 동안 멈췄습니다. 인프라 담당자가 같은 일이 다시 생기지 않게 하려고 아래 자료를 모았습니다.

■ 자료 1. 로그 서버 보관 설정
# log-server/retention.conf (2026-04-18 수정)
storage.path = /data/logs
retention.days = 21
compress = false
cleanup.schedule = 03:00

■ 자료 2. 로그 서버 디스크 현황
[log-server 디스크 현황, 2026-05-16 조회]

항목 | 값
디스크 전체 용량(GB) | 300
하루 평균 로그 양(GB) | 18
사용률 | 100%

■ 자료 3. 로그 보관 기준
[로그 보관 기준, 인프라 문서]

- 서비스 로그는 14일 동안 보관하고 그 뒤에는 지웁니다.
- 보관 기간을 늘릴 때는 디스크 용량을 먼저 계산합니다.
- 디스크 사용률이 80%를 넘으면 담당자에게 알립니다.',
    '자료를 검토해 디스크가 가득 찬 원인을 계산으로 설명하고, 바로 할 조치와 재발 방지 방법을 정리한 보고서를 작성하세요.',
    '- 보관 기간이 기준보다 길게 설정되어 쌓이는 로그 양이 디스크 용량을 넘습니다. (자료: "retention.days = 21")',
    '18 * 21 = 378
378 > 300
18 * 14 = 252
252 < 300
21 != 14',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '로그 서버 디스크 부족 경보 원인 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '보관 설정 파일에 적힌 보관 기간 값을 찾았는가', '21', NULL, 25),
    ('JUDGE', '디스크가 가득 찬 원인을 계산으로 설명했는가', NULL, '["하루 로그 양에 설정된 보관 기간을 곱해 필요한 용량을 구한다", "그 값이 디스크 전체 용량을 넘는다는 점을 보인다", "설정된 보관 기간과 기준의 보관 기간을 나란히 인용한다"]', 30),
    ('JUDGE', '바로 할 조치를 정했는가', NULL, '["보관 기간을 기준 값으로 되돌린다", "기준 값일 때 필요한 용량이 디스크 안에 들어오는지 계산한다"]', 25),
    ('JUDGE', '재발 방지 방법을 제안했는가', NULL, '["사용률 알림이 왜 오지 않았는지 확인하자고 적는다", "보관 기간을 바꿀 때 용량을 계산하는 절차를 지키게 한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== DevOps / 중급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '새벽 급여 계산 배치의 잦은 실패 원인 조사',
    '■ 상황
직원 56명이 일하는 급여 정산 대행 서비스 회사입니다. 매일 새벽 도는 급여 계산 배치가 이번 달 들어 사흘에 한 번꼴로 실패해 아침마다 다시 돌리고 있습니다. 플랫폼팀이 새벽 작업 일정을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 새벽 작업 일정
[새벽 작업 일정, 2026-06 기준]

작업 | 시작 시각 | 평균 소요 시간(분)
데이터베이스 백업 | 01:00 | 150
급여 계산 배치 | 03:00 | 45
통계 집계 | 04:30 | 30

■ 자료 2. 백업 소요 시간 추이
[데이터베이스 백업 소요 시간]

월 | 평균 소요 시간(분)
3월 | 95
4월 | 110
5월 | 130
6월 | 150

■ 자료 3. 급여 계산 배치 실패 기록
[급여 계산 배치 실패 기록, 6월]

- 실패한 날: 6월 2일, 5일, 8일, 11일
- 실패 오류: 표 잠금 대기 시간 초과
- 실패한 날의 백업 종료 시각: 03:20 이후

■ 자료 4. 새벽 작업 운영 기준
[새벽 작업 운영 기준]

- 백업 중에는 급여 표에 잠금이 걸립니다.
- 작업 사이에는 20분 이상 여유를 둡니다.
- 소요 시간이 늘면 분기마다 일정을 다시 맞춥니다.',
    '자료를 검토해 급여 계산 배치가 실패하는 원인을 일정과 소요 시간으로 설명하고, 일정을 어떻게 고칠지 보고서로 작성하세요.',
    '- 백업이 평균 3시 30분에 끝나 3시에 시작하는 급여 계산 배치와 겹칩니다. (자료: "데이터베이스 백업 | 01:00 | 150")
- 백업 소요 시간이 석 달 동안 계속 늘었는데 일정은 그대로입니다. (자료: "6월 | 150")',
    '150 - 95 = 55
150 / 60 = 2.5
150 > 95',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '새벽 급여 계산 배치의 잦은 실패 원인 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '새벽 작업 일정에서 백업의 평균 소요 시간을 찾았는가', '150', NULL, 25),
    ('JUDGE', '실패 원인을 일정과 소요 시간으로 설명했는가', NULL, '["백업 시작 시각에 소요 시간을 더해 끝나는 시각을 구한다", "그 시각이 급여 계산 배치의 시작보다 늦다는 점을 보인다", "백업 중 급여 표에 잠금이 걸린다는 기준과 실패 오류를 연결한다"]', 35),
    ('JUDGE', '소요 시간이 늘어 온 추이를 짚었는가', NULL, '["월별 백업 소요 시간을 견줘 늘어난 폭을 계산한다", "일정을 다시 맞추지 않았다는 점을 기준과 견준다"]', 20),
    ('JUDGE', '일정을 어떻게 고칠지 제안했는가', NULL, '["백업이 끝난 뒤 여유를 두고 급여 계산 배치를 시작하게 한다", "뒤 작업과의 여유도 함께 확인한다", "시각을 고정하지 않고 앞 작업이 끝나면 시작하게 하는 방법을 견준다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '비밀 값 교체 뒤 일부 서버의 인증 실패 조사',
    '■ 상황
직원 62명이 일하는 전자 영수증 서비스 회사입니다. 지난 화요일 데이터베이스 비밀번호를 정기 교체한 뒤 영수증 발급이 간헐적으로 실패한다는 가맹점 문의가 이틀 동안 44건 들어왔습니다. 플랫폼팀이 서버별 상태를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 서버별 설정 반영 현황
[receipt-api 서버 설정 반영 현황, 2026-06-11 조회]

서버 | 비밀 값 버전 | 마지막 재시작
api-01 | v14 | 2026-06-09 02:10
api-02 | v14 | 2026-06-09 02:12
api-03 | v13 | 2026-05-21 11:40
api-04 | v14 | 2026-06-09 02:15
api-05 | v13 | 2026-05-21 11:44

■ 자료 2. 비밀 값 교체 작업 기록
[2026-06-09 비밀 값 교체 작업]

02:00 데이터베이스 비밀번호를 v14로 교체
02:05 서버 재시작 시작
02:20 작업 완료 보고: 서버 5대 모두 재시작
02:30 이전 비밀번호 v13 폐기

■ 자료 3. 발급 실패 집계
[영수증 발급 실패 집계, 2026-06-09 ~ 2026-06-10]

항목 | 값
전체 발급 요청 수 | 150,000
실패한 요청 수 | 60,000
실패 오류: 데이터베이스 인증 실패

■ 자료 4. 비밀 값 교체 절차
[비밀 값 교체 절차]

- 모든 서버가 새 값을 읽은 것을 확인한 뒤 이전 값을 폐기합니다.
- 서버는 재시작할 때만 비밀 값을 다시 읽습니다.
- 확인은 서버별 비밀 값 버전으로 합니다.',
    '자료를 검토해 발급이 간헐적으로 실패하는 원인을 서버별 현황과 집계로 설명하고, 지금 할 조치와 교체 절차의 보완점을 보고서로 작성하세요.',
    '- 서버 두 대가 재시작되지 않아 폐기된 이전 비밀 값을 그대로 쓰고 있습니다. (자료: "api-03 | v13 | 2026-05-21 11:40")
- 완료 보고와 달리 실제로 재시작된 서버는 세 대뿐입니다. (자료: "02:20 작업 완료 보고: 서버 5대 모두 재시작")
- 실패 비율이 이전 값을 쓰는 서버의 비율과 같습니다. (자료: "실패한 요청 수 | 60,000")',
    '60,000 / 150,000 = 40%
2 / 5 = 40%
5 - 3 = 2',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '비밀 값 교체 뒤 일부 서버의 인증 실패 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '발급 실패 집계에서 실패한 요청 수를 찾았는가', '60,000', NULL, 25),
    ('JUDGE', '실패 원인을 서버별 현황으로 설명했는가', NULL, '["이전 비밀 값 버전을 쓰는 서버를 현황에서 짚는다", "그 서버들의 마지막 재시작이 교체 작업 전이라는 점을 든다", "실패 비율이 그 서버들의 비율과 같다는 점을 계산으로 보인다"]', 35),
    ('JUDGE', '작업 기록의 문제를 짚었는가', NULL, '["모두 재시작했다는 완료 보고가 현황과 다름을 짚는다", "확인 없이 이전 값을 폐기한 점을 절차와 견준다"]', 20),
    ('JUDGE', '지금 할 조치와 절차의 보완점을 적었는가', NULL, '["남은 서버를 재시작해 새 값을 읽게 한다", "서버별 비밀 값 버전을 확인한 뒤에만 폐기하도록 절차에 확인 단계를 넣는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '운영 서버의 잦은 재시작 원인 조사',
    '■ 상황
직원 53명이 일하는 전자책 구독 서비스 회사입니다. 시험 환경에서는 문제없던 새 버전이 운영 환경에 올라간 뒤 하루에도 수십 번 재시작됩니다. 플랫폼팀이 두 환경의 설정을 견주어 보려고 아래 자료를 모았습니다.

■ 자료 1. 시험 환경 배포 설정
# reader-api/staging.yml
replicas: 2
resources:
  memory-limit-mb: 2048
  cpu-limit: 2
env:
  WORKER_COUNT: 8

■ 자료 2. 운영 환경 배포 설정
# reader-api/production.yml (2026-06-09 배포)
replicas: 6
resources:
  memory-limit-mb: 512
  cpu-limit: 2
env:
  WORKER_COUNT: 8

■ 자료 3. 운영 환경 재시작 기록
[reader-api 운영 환경, 2026-06-10 하루]

항목 | 값
메모리 초과로 인한 재시작 횟수 | 37
재시작 직전 평균 메모리 사용량(MB) | 508
작업 프로세스 하나의 평균 메모리 사용량(MB) | 180

■ 자료 4. 환경 설정 관리 기준
[환경 설정 관리 기준]

- 운영 환경과 시험 환경의 자원 제한은 같은 값으로 둡니다.
- 복제 수만 환경에 따라 다르게 둘 수 있습니다.
- 자원 제한을 바꾸면 두 환경에 함께 반영합니다.',
    '자료를 검토해 운영 환경에서만 재시작이 잦은 원인을 계산으로 설명하고, 설정을 어떻게 고칠지와 관리 절차의 보완점을 보고서로 작성하세요.',
    '- 운영 환경의 메모리 제한이 시험 환경의 4분의 1이라 작업 프로세스 여덟 개를 띄우기에 모자랍니다. (자료: "memory-limit-mb: 512")
- 메모리 사용량이 제한에 닿을 때마다 재시작이 일어났습니다. (자료: "메모리 초과로 인한 재시작 횟수 | 37")',
    '512 != 2048
2048 / 512 = 4
180 * 8 = 1,440
1,440 > 512
1,440 < 2048',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '운영 서버의 잦은 재시작 원인 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '운영 환경 설정에서 메모리 제한 값을 찾았는가', '512', NULL, 15),
    ('FIND', '재시작 기록에서 메모리 초과로 인한 재시작 횟수를 찾았는가', '37', NULL, 15),
    ('JUDGE', '재시작이 잦은 원인을 계산으로 설명했는가', NULL, '["작업 프로세스 수와 하나의 메모리 사용량을 곱해 필요한 메모리를 구한다", "그 값이 운영 환경의 제한을 넘고 시험 환경의 제한 안이라는 점을 보인다", "두 환경의 메모리 제한을 나란히 인용한다"]', 35),
    ('JUDGE', '설정을 어떻게 고칠지 정했는가', NULL, '["운영 환경의 메모리 제한을 시험 환경과 같게 맞춘다", "작업 프로세스 수를 줄이는 방법과 견줘 판단한다"]', 20),
    ('JUDGE', '관리 절차의 보완점을 짚었는가', NULL, '["자원 제한을 같게 둔다는 기준이 지켜지지 않은 점을 든다", "두 환경의 설정 차이를 배포 전에 검사하는 방법을 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '빌드와 배포 과정 소요 시간 보고 검증',
    '■ 상황
개발자 30명이 하루 40번 넘게 코드를 합치는 직원 60명 규모의 인사 관리 솔루션 회사입니다. 코드를 합친 뒤 배포까지 너무 오래 걸린다는 개발자 불만이 커졌는데, 플랫폼팀 보고에는 목표 시간 안이라고 적혀 있습니다. 팀장이 수치를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 단계별 소요 시간 집계
[6월 2주 빌드와 배포 과정 평균 소요 시간]

단계 | 평균 소요 시간(분)
빌드 | 6
자동 시험 | 24
이미지 만들기 | 8
배포 | 5

■ 자료 2. 플랫폼팀 주간 보고
[6월 2주 플랫폼팀 보고]

- 빌드와 배포 과정 평균 소요 시간: 19분
- 목표 시간 30분 안입니다.
- 자동 시험은 단계가 따로 돌아 집계에서 뺐습니다.

■ 자료 3. 빌드 과정 설정
# ci/pipeline.yml (2026-05-21 수정)
stages: [build, test, image, deploy]
test:
  parallel: 1
  retry: 2

■ 자료 4. 빌드 과정 운영 목표
[빌드와 배포 과정 운영 목표]

- 코드를 합친 뒤 배포가 끝날 때까지 30분 안에 마칩니다.
- 소요 시간에는 모든 단계를 넣습니다.
- 자동 시험은 4개로 나눠 동시에 돌립니다.',
    '자료를 검토해 보고된 소요 시간이 운영 목표의 기준대로 계산되었는지 확인하고, 시간을 줄일 방법을 계산과 함께 보고서로 작성하세요.',
    '- 가장 오래 걸리는 단계를 빼고 계산해 목표 안으로 보였습니다. (자료: "- 자동 시험은 단계가 따로 돌아 집계에서 뺐습니다.")
- 자동 시험을 나눠 돌리지 않아 운영 목표의 설정과 다릅니다. (자료: "parallel: 1")',
    '6 + 24 + 8 + 5 = 43
43 > 30
6 + 8 + 5 = 19
24 / 4 = 6
6 + 6 + 8 + 5 = 25
25 < 30',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '빌드와 배포 과정 소요 시간 보고 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '소요 시간 집계에서 자동 시험 단계의 평균 소요 시간을 찾았는가', '24', NULL, 15),
    ('FIND', '플랫폼팀 보고에 적힌 평균 소요 시간을 찾았는가', '19', NULL, 15),
    ('JUDGE', '보고된 소요 시간이 기준대로 계산되었는지 확인했는가', NULL, '["모든 단계를 더해 실제 소요 시간을 구한다", "보고된 값이 자동 시험을 뺀 합계임을 계산으로 보인다", "실제 소요 시간이 목표를 넘는다는 점을 적는다"]', 30),
    ('JUDGE', '시간을 줄일 방법을 계산과 함께 제안했는가', NULL, '["자동 시험을 운영 목표대로 나눠 돌렸을 때의 시간을 계산한다", "그때의 전체 소요 시간이 목표 안인지 확인한다"]', 25),
    ('JUDGE', '보고 방식의 개선안을 냈는가', NULL, '["모든 단계를 넣어 집계하게 한다", "개발자가 체감하는 시간과 같은 기준으로 보고하게 한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '월 클라우드 비용 보고와 청구 금액 대조',
    '■ 상황
직원 49명이 일하는 온라인 설문 도구 회사입니다. 5월 클라우드 청구 금액이 인프라팀이 보고한 금액보다 많다는 재무팀 연락을 받았습니다. 인프라팀이 서버 목록과 보고 내용을 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 5월 서버 사용 내역
[5월 서버 사용 내역, 클라우드 청구서 기준]

용도 | 대수 | 한 대 월 요금(원) | 금액(원)
서비스용 | 8 | 120,000 | 960,000
배치 작업용 | 4 | 200,000 | 800,000
시험 환경용 | 6 | 120,000 | 720,000

■ 자료 2. 인프라팀 5월 비용 보고
[5월 인프라 비용 보고]

- 서버 비용 합계: 1,760,000원
- 4월과 같은 수준으로 예산 2,000,000원 안입니다.
- 특이 사항 없음

■ 자료 3. 시험 환경 운영 기록
[시험 환경 운영 기록]

2026-02-10 신규 기능 시험용으로 서버 6대 생성
2026-03-31 시험 종료, 서버 삭제 예정으로 표시
2026-04-01 이후 접속 기록 없음

■ 자료 4. 인프라 비용 관리 기준
[인프라 비용 관리 기준]

- 월 비용 보고는 청구서의 모든 항목을 더해 작성합니다.
- 쓰지 않는 서버는 종료 뒤 7일 안에 지웁니다.
- 월 서버 예산은 2,000,000원입니다.',
    '자료를 검토해 보고한 금액과 청구 금액이 다른 원인을 정리하고, 비용을 줄일 조치와 보고 방식의 개선안을 보고서로 작성하세요.',
    '- 보고서의 합계에는 시험 환경용 서버 금액이 빠져 있습니다. (자료: "- 서버 비용 합계: 1,760,000원")
- 시험이 끝난 서버를 지우지 않아 두 달째 요금이 나가고 있습니다. (자료: "2026-03-31 시험 종료, 서버 삭제 예정으로 표시")',
    '960,000 + 800,000 + 720,000 = 2,480,000
960,000 + 800,000 = 1,760,000
2,480,000 != 1,760,000
2,480,000 > 2,000,000
6 * 120,000 = 720,000',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '월 클라우드 비용 보고와 청구 금액 대조')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '인프라팀 보고에 적힌 서버 비용 합계를 찾았는가', '1,760,000', NULL, 15),
    ('FIND', '사용 내역에서 시험 환경용 서버의 금액을 찾았는가', '720,000', NULL, 15),
    ('JUDGE', '금액이 다른 원인을 자료 근거로 설명했는가', NULL, '["사용 내역의 세 금액을 더해 실제 합계를 구한다", "보고 금액이 시험 환경용을 뺀 합계와 같다는 점을 보인다", "실제 합계가 월 예산을 넘는다는 점을 적는다"]', 35),
    ('JUDGE', '비용을 줄일 조치를 정했는가', NULL, '["접속 기록이 없는 시험 환경 서버를 지우자고 제안한다", "지운 뒤 월 비용이 얼마가 되는지 계산한다"]', 20),
    ('JUDGE', '보고 방식의 개선안을 냈는가', NULL, '["청구서의 모든 항목을 더한다는 기준을 지키게 한다", "쓰지 않는 서버를 정기적으로 찾는 방법을 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '배포 실패 때 자동 되돌리기가 늦은 원인 분석',
    '■ 상황
하루 거래 20만 건을 처리하는 직원 58명 규모의 간편 송금 앱 회사입니다. 지난 수요일 배포한 새 버전이 오류를 냈는데 자동 되돌리기가 늦게 걸려 송금 실패가 이어졌습니다. 플랫폼팀이 배포 설정을 다시 보려고 아래 자료를 모았습니다.

■ 자료 1. 배포 상태 확인 설정
# transfer-api/deploy.yml (2026-05-06 수정)
health-check:
  path: /health
  interval-seconds: 30
  failure-threshold: 10
rollback:
  auto: true

■ 자료 2. 배포 사고 경과 기록
[2026-06-03 배포 사고 경과]

20:00:10 새 버전 배포 시작
20:00:40 상태 확인 첫 실패
20:05:10 상태 확인 연속 실패 기준 도달, 자동 되돌리기 시작
20:06:30 이전 버전으로 복구 완료
사고 구간 송금 실패: 2,340건

■ 자료 3. 배포 운영 기준
[배포 운영 기준]

- 새 버전이 상태 확인에 실패하면 60초 안에 자동 되돌리기를 시작합니다.
- 상태 확인 설정을 바꿀 때는 되돌리기까지 걸리는 시간을 계산해 적습니다.
- 송금 서비스의 배포는 거래가 적은 새벽에 합니다.

■ 자료 4. 5월 6일 설정 변경 메모
[변경 메모]

- 배포 직후 잠깐의 실패로 되돌리기가 자주 걸려 실패 기준을 3회에서 올렸습니다.
- 되돌리기까지 걸리는 시간은 계산하지 않았습니다.',
    '자료를 검토해 자동 되돌리기가 늦게 걸린 원인을 계산으로 설명하고, 설정을 어떻게 바꿀지와 운영 기준에서 지켜지지 않은 점을 보고서로 작성하세요.',
    '- 실패 기준이 높아 상태 확인 간격을 곱하면 되돌리기 시작까지 5분이 걸립니다. (자료: "failure-threshold: 10")
- 거래가 많은 저녁 시간에 배포해 운영 기준의 배포 시간대를 지키지 않았습니다. (자료: "20:00:10 새 버전 배포 시작")',
    '30 * 10 = 300
300 > 60
300 / 60 = 5
30 * 2 = 60',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '배포 실패 때 자동 되돌리기가 늦은 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '상태 확인 설정에서 연속 실패 기준 값을 찾았는가', '10', NULL, 15),
    ('FIND', '사고 경과 기록에서 송금 실패 건수를 찾았는가', '2,340', NULL, 15),
    ('JUDGE', '되돌리기가 늦게 걸린 원인을 계산으로 설명했는가', NULL, '["확인 간격과 실패 기준을 곱해 되돌리기 시작까지 걸리는 시간을 구한다", "그 시간이 운영 기준의 시간을 넘는다는 점을 보인다", "사고 경과의 시각과 계산이 맞는지 확인한다"]', 30),
    ('JUDGE', '설정을 어떻게 바꿀지 제안했는가', NULL, '["운영 기준 안에 들어오는 간격과 실패 기준의 조합을 계산해 제시한다", "잠깐의 실패로 되돌리기가 걸리던 문제를 함께 다룬다"]', 20),
    ('JUDGE', '운영 기준에서 지켜지지 않은 점을 짚었는가', NULL, '["되돌리기 시간을 계산하지 않고 설정을 바꾼 점을 든다", "배포 시간대가 기준과 다름을 지적한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '롤링 배포 중 파드 부족으로 결제 요청 실패 증가',
    '■ 상황
직원 48명이 일하는 커머스 솔루션 회사입니다. 이번 주 화요일 저녁 배포부터 결제 승인 요청이 실패한다는 문의가 이틀 동안 34건 들어왔습니다. 배포는 성공했는데, 배포가 진행되는 동안에만 실패가 몰린다는 제보를 받았습니다. 운영팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 배포 중 요청 실패 집계
[화요일 배포 시간대 요청 실패 집계, 모니터링 자동 추출]

배포 시작 19:02 | 실패 3건 | 성공 41건
배포 시작 19:07 | 실패 12건 | 성공 38
배포 시작 19:12 | 실패 9건 | 성공 40
배포 시작 19:17 | 실패 2건 | 성공 43
합계 | 실패 26건 | 성공 162

■ 자료 2. 배포 설정 파일
# deploy/rolling.yaml
strategy:
  type: RollingUpdate
  rollingUpdate:
    maxSurge: 0
    maxUnavailable: 50%
minAvailable: 2
replicas: 4

■ 자료 3. 파드 상태 로그
2026-03-10 19:04:11 WARN pod.order-api-7d9 restart count=3
2026-03-10 19:04:15 ERROR probe failed order-api /healthz connection refused
2026-03-10 19:05:02 INFO pod.order-api-7d9 ready=0
2026-03-10 19:07:44 WARN pod.order-api-6f2 unavailable',
    '자료를 검토해 실패가 늘어난 원인을 정리하고, 오늘 적용할 조치와 우선순위를 보고서로 제출하세요.',
    '- 동시 교대 인원이 절반이라 배포 중 준비 파드가 크게 줄어 실패가 집중됩니다. (자료: "maxUnavailable: 50%")
- 전체 4개 중 2개만 남도록 설정이라 실제 교대 인원은 2개가 아니라 50%입니다. (자료: "minAvailable: 2")',
    '4 * 50% = 2
3 + 12 + 9 + 2 = 26',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '롤링 배포 중 파드 부족으로 결제 요청 실패 증가')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '배포 설정에서 실패 원인 값', '50%', NULL, 35),
    ('JUDGE', '실패 원인을 자료 근거로 설명', NULL, '["교대 설정과 파드 수를 함께 인용", "배포 시간과 실패 집중 시점을 대조"]', 40),
    ('JUDGE', '오늘 할 조치와 우선순위', NULL, '["교대 설정 조정을 먼저 제시", "이미 발생한 실패 요청 처리 방법"]', 25)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '스테이징 배포 실패와 이미지 푸시 지연 원인 분석 보고서',
    '■ 상황
직원 62명이 개발과 운영을 함께 하는 커머스 SaaS 회사로, 주문과 재고 관리를 외부 판매점에 제공합니다. 서비스는 컨테이너 이미지 12개로 구성되고 매일 스테이징에 배포한 뒤 다음 날 운영으로 올립니다. 그런데 최근 3주간 스테이징 배포가 제때 끝나지 않는 사례가 늘었고, 이미지 푸시 단계에서 실패한다는 문의가 운영팀에 19건 들어왔습니다. 담당 팀은 배포 소요 시간과 실패 원인을 파악하려고 파이프라인 로그, 인프라팀 메일, 주별 집계 자료, 설정 파일을 모았습니다.

■ 자료 1. 배포 파이프라인 실행 로그
[pipeline] run_id=8842 branch=release/2.14 stage=staging
[09:12:04] step1/checkout done in 38s
[09:12:51] step2/dependency-install done in 47s
[09:13:26] step3/build-image start tag=order-api:2.14.0-rc.7
[09:17:38] step3/build-image done in 252s
[09:17:41] step4/push-image start registry=registry.internal/order-api
[09:23:55] step4/push-image FAILED code=REGISTRY_507 message="insufficient storage for layer upload" attempt=1/3
[09:24:02] step4/push-image retry start attempt=2/3
[09:31:16] step4/push-image FAILED code=REGISTRY_507 message="insufficient storage for layer upload" attempt=2/3
[09:31:24] step4/push-image retry start attempt=3/3
[09:38:41] step4/push-image FAILED code=REGISTRY_507

■ 자료 2. 인프라팀 메일
보낸 사람: infra-team@company.internal
받은 사람: dev-tools@company.internal
제목: 레지스트리 저장 용량 관련 회신 (2026-07-07)

노드웨이브 팀장님께,

조회 요청하신 레지스트리 저장 상태에 대한 내용을 아래와 같이 회신합니다.

1. 컨테이너 이미지 저장소 현재 사용량은 468GiB이며, 할당된 한도는 500GiB입니다.
2. 정리 정책은 90일 이상 참조되지 않은 태그를 삭제하는 방식으로 운영 중이며, 최근 30일간 삭제된 태그는 1,247개입니다.
3. 현재 저장소에는 프론트엔드 이미지 12종, 백엔드 이미지 9종이 등록되어 있습니다.

추가로 확인이 필요하시면 말씀해 주세요.
infra-team 드림

■ 자료 3. 주별 배포 집계 표
기간 | 배포 시도 | 성공 | 실패 | 평균 소요(분)
6월 1주 | 42 | 35 | 7 | 18
6월 2주 | 55 | 42 | 13 | 24
6월 3주 | 61 | 37 | 24 | 31
합계 | 158 | 114 | 44 | -

* 실패 사유 분류는 담당 팀에서 수집 중이며, 위 표는 배포 시도 건수와 실패 건수만 기록합니다.

■ 자료 4. 파이프라인 설정 파일
registry:
  push_timeout_seconds: 600
  retry:
    max_attempts: 3
    backoff_seconds: 8
cache:
  image_tag_ttl_days: 30
  cleanup_schedule: "0 3 * * *"
  keep_untagged: true',
    '자료에 제시된 파이프라인 로그, 인프라팀 메일, 주별 집계 표, 설정 파일을 검토해 스테이징 배포 실패의 원인을 자료에 적힌 수치로 설명하고, 오늘 취할 조치와 우선순위를 정해 보고서 형식으로 제출하세요. 보고서에는 원인 분석, 즉시 조치, 재발 방지 계획을 포함하고, 각 판단의 근거가 된 수치를 함께 적어야 합니다.',
    '- 저장소 사용량이 한도에 근접해 있다는 사실을 알려 주는 값으로, 푸시 실패의 직접 원인을 파악하는 근거가 됩니다. (자료: "컨테이너 이미지 저장소 현재 사용량은 468GiB이며, 할당된 한도는 500GiB입니다.")
- 정리 정책의 기준 기간을 알려 주는 문장으로, 설정 파일에 적힌 캐시 유지 기간과 비교해야 할 지점입니다. (자료: "정리 정책은 90일 이상 참조되지 않은 태그를 삭제하는 방식으로 운영 중이며, 최근 30일간 삭제된 태그는 1,247개입니다.")
- 설정 파일에 적힌 이미지 태그 유지 기간으로, 메일에 적힌 정리 정책 기준과 다른 값이므로 대조해야 합니다. (자료: "image_tag_ttl_days: 30")',
    '7 + 13 + 24 = 44
42 + 55 + 61 = 158
31 - 18 = 13
24 > 13
600 - 252 = 348
468 < 500',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '스테이징 배포 실패와 이미지 푸시 지연 원인 분석 보고서')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '주별 집계 표에서 3주차에 실패한 배포 건수를 찾았습니다.', '24', NULL, 15),
    ('FIND', '인프라팀 메일에 적힌 컨테이너 이미지 저장소의 현재 사용량을 찾았습니다.', '468', NULL, 15),
    ('JUDGE', '배포 실패의 원인을 자료에 적힌 수치로 설명했는가', NULL, '["실패 코드와 함께 푸시 단계의 소요 시간을 수치로 인용했다", "저장소 사용량과 한도 수치를 함께 언급하며 용량 부족 가능성을 근거로 제시했다", "3주 동안 실패 건수와 평균 소요 시간이 함께 증가한 흐름을 수치로 짚었다"]', 25),
    ('JUDGE', '오늘 취할 조치와 우선순위를 정해 제시했는가', NULL, '["즉시 적용 가능한 조치와 구조 개선 조치를 구분해 적었다", "각 조치의 실행 순서나 우선순위를 명시했다", "조치 효과를 확인할 지표와 시점을 함께 제시했다"]', 20),
    ('JUDGE', '태그 정리 주기와 캐시 유지 기간의 관계를 판단해 근거로 든 않았는가', NULL, '["메일에 적힌 정리 정책 기준과 설정 파일의 유지 기간 값을 함께 인용했다", "두 값이 어떻게 다른지 수치로 비교해 설명했다", "정리 정책 조정이나 캐시 설정 변경 필요성을 판단으로 제시했다"]', 15),
    ('JUDGE', '재발 방지 계획을 구체적인 지표와 함께 제시했는가', NULL, '["배포 실패율이나 소요 시간을 추적할 지표를 명시했다", "확인 시기와 확인 방법을 함께 적었다", "단기 조치와 장기 개선을 구분해 계획을 세웠다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '저녁 배포 후 파드 반복 재시작과 예약 오류율 증가 원인 분석',
    '■ 상황
직원 63명이 일하는 실내 스포츠 시설 예약 서비스 회사입니다. 이번 주 화요일 저녁 배포 이후 예약 화면 오류 문의가 급증했고, 운영팀이 파드 상태를 확인해 보니 컨테이너가 계속 재시작되는 상태였습니다. 담당 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 파드 이벤트 로그
2026-04-07 19:03:12 Warning Unhealthy pod/reserve-api-6f4d7b9c8-x2kq (my-namespace) Probe failed: liveness probe failed: Get "http://10.244.3.17:8080/health": context deadline exceeded (Client.Timeout exceeded while awaiting headers)
2026-04-07 19:03:27 Warning BackOff pod/reserve-api-6f4d7b9c8-x2kq Back-off restarting failed container reserve-api
2026-04-07 19:03:58 Warning Unhealthy pod/reserve-api-6f4d7b9c8-x2kq (my-namespace) Probe failed: liveness probe failed: Get "http://10.244.3.17:8080/health": context deadline exceeded (Client.Timeout exceeded while awaiting headers)
2026-04-07 19:04:31 Warning Unhealthy pod/reserve-api-6f4d7b9c8-m5p4 (my-namespace) Probe failed: liveness probe:Get

■ 자료 2. 배포 매니페스트
# reserve-api/deploy.yaml (4월 7일 배포본)
apiVersion: apps/v1
kind: Deployment
metadata:
  name: reserve-api
spec:
  replicas: 4
  template:
    spec:
      containers:
        - name: reserve-api
          image: registry.example.com/reserve-api:2.7.0
          ports:
            - containerPort: 8080
          livenessProbe:
            httpGet:
              path: /health
              port: 8080
            initialDelaySeconds: 30
            periodSeconds: 15
            timeoutSeconds: 5
            failureThreshold: 2
          readinessProbe:
            httpGet:
              path: /health
              port: 8080
            initialDelaySeconds: 10
            periodSeconds: 5

■ 자료 3. 모니터링 요약
[4월 7일 19시~20시 파드 상태, 모니터링 대시보드 자동 집계]

파드 | 재시작 횟수 | 상태
reserve-api-6f4d7b9c8-x2kq | 14 | Running
reserve-api-6f4d7b9c8-m5p4 | 11 | Running
reserve-api-6f4d7b9c8-tj9w | 13 | Running
reserve-api-6f4d7b9c8-hv2n | 0 | Running

합계 | 38 | -
평균 응답 시간: 1,240ms
오류율: 6.3%

■ 자료 4. 운영팀 메일
보낸 사람: 운영팀 정훈
받는 사람: 개발팀
제목: 4월 7일 저녁 배포 후 파드 재시작 건수 확인 요청

안녕하세요, 운영팀입니다.
4월 7일 19시 배포 이후 파드가 계속 재시작된다고 보고되었습니다.
모니터링에 잡힌 재시작은 총 38회로 집계되었습니다.
앱 시작 시간을 따로 측정해 보니 배포 후 실제로 요청을 받기까지 52초가 걸렸습니다.
내일 오전까지 원인 확인 결과를 회신해 주세요.',
    '자료를 검토해 파드가 반복 재시작되는 원인을 정리하고, 오늘 할 조치와 재발을 막는 개선안을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 헬스 체크 대기가 30초인데 앱이 준비되는 데 52초가 걸려 배포 직후 헬스 체크가 계속 실패합니다. (자료: "initialDelaySeconds: 30")
- 모니터링 표의 재시작 횟수 합계는 38회로 메일의 총 집계와 일치합니다. (자료: "합계 | 38")',
    '14 + 11 + 13 + 0 = 38
52 > 30',
    90, 65
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '저녁 배포 후 파드 반복 재시작과 예약 오류율 증가 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '운영팀 메일에 적힌 파드 재시작 총 횟수를 찾았는가', '38', NULL, 20),
    ('FIND', '메일에 적힌 앱 실제 시작 시간을 찾았는가', '52', NULL, 20),
    ('JUDGE', '파드 반복 재시작의 원인을 자료 근거로 설명했는가', NULL, '["매니페스트의 헬스 체크 대기와 앱 실제 시작 시간을 비교해 먼저 실패함을 지적한다", "재시작 횟수 합계와 메일 집계를 함께 인용한다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["헬스 체크 설정 완화를 먼저 할 일로 제시한다", "재시작 중인 파드를 어떻게 처리할지 적는다"]', 20),
    ('JUDGE', '재발을 막을 개선안을 제시했는가', NULL, '["시작 대기 시간을 측정해 반영하는 방법을 적는다", "배포 후 상태를 확인하는 시점을 정한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '무중단 배포 전환 후 5xx 급증 원인 분석',
    '■ 상황
직원 40명이 일하는 반려동물 용품 쇼핑몰입니다. 이번 주 월요일부터 저녁마다 결제가 실패한다는 고객 문의가 사흘 동안 27건 들어왔습니다. 담당 팀이 원인을 찾으려고 아래 자료를 모았습니다.

■ 자료 1. 쿠폰 지급 로그
2026-03-09 21:04:11 INFO coupon.issue order=A-5512 delayMin=135 amount=3000
2026-03-09 21:04:11 INFO coupon.issue order=A-5512 delayMin=135 amount=3000
2026-03-09 21:17:42 INFO coupon.issue order=A-5530 delayMin=95 amount=3000
2026-03-09 21:30:05 INFO coupon.issue order=A-5547 delayMin=142 amount=3000
2026-03-09 21:41:58 INFO coupon.issue order=A-5561 delayMin=101 amount=3000

■ 자료 2. 쿠폰 지급 설정 파일
# coupon-service/application.yml (3월 4일 배포본)
coupon:
  delay-threshold-minutes: 90
  amount: 3000
  retry-on-timeout: true

■ 자료 3. 재무팀 메일
보낸 사람: 재무팀 이수진
받는 사람: 배송운영팀
제목: 3월 2주 배송 지연 쿠폰 지급액 확인 요청

안녕하세요, 재무팀 이수진입니다.
3월 2주 배송 지연 쿠폰 지급액이 1,236,000원으로 집계되었습니다.
평소 주간 지급액은 60만 원 안팎이었습니다.
배송 관제 기준으로 같은 주에 2시간 넘게 늦은 배송은 204건이었습니다.
지급 기준이 바뀌었는지 확인 부탁드립니다.',
    '자료를 검토해 쿠폰 지급액이 늘어난 원인을 정리하고, 오늘 할 조치와 재발을 막는 방법을 우선순위와 함께 A4 1쪽 보고서로 제출하세요.',
    '- 설정의 지급 기준이 90분이라 2시간보다 덜 늦은 배송에도 쿠폰이 나갑니다. (자료: "delay-threshold-minutes: 90")
- 같은 주문에 같은 시각 쿠폰이 두 번 지급되어 중복 지급이 의심됩니다. (자료: "21:04:11 INFO coupon.issue order=A-5512")',
    '204 * 3,000 != 1,236,000
95 > 90
101 > 90',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '무중단 배포 전환 후 5xx 급증 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '쿠폰 지급 설정에서 원인이 되는 값을 찾았는가', '90', NULL, 25),
    ('JUDGE', '지급액이 늘어난 원인을 자료 근거로 설명했는가', NULL, '["설정의 지급 기준과 회사의 2시간 기준이 다름을 지적한다", "같은 주문에 쿠폰이 두 번 지급된 로그를 근거로 든다", "메일의 지급액과 지연 건수를 함께 인용한다"]', 35),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["설정 값 수정을 먼저 할 일로 제시한다", "이미 잘못 지급된 쿠폰을 어떻게 처리할지 적는다"]', 20),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["주문 하나에 쿠폰이 몇 번 나갔는지 확인하는 방법을 적는다", "설정을 고친 뒤 지급액을 다시 확인할 시점을 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== DevOps / 고급 (6개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '서비스 가용성 보고의 계산 기준과 실제 장애 시간 대조',
    '■ 상황
기업 고객 220곳과 가용성 약정을 맺은 직원 128명 규모의 화상 회의 솔루션 회사입니다. 5월 가용성이 약정을 지켰다는 보고가 나갔는데, 한 고객사가 자기 회사의 장애 기록으로는 약정을 어겼다며 요금 감면을 요청했습니다. 플랫폼팀이 가용성 계산을 다시 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 5월 장애 기록
[5월 장애 기록, 31일 기준 전체 44,640분]

날짜 | 장애 내용 | 지속 시간(분)
5월 7일 | 회의 접속 불가 | 38
5월 19일 | 화면 공유 불가 | 95
5월 26일 | 예정된 점검 | 120

■ 자료 2. 5월 가용성 보고
[5월 가용성 보고]

- 장애 시간: 38분
- 가용성: 99.91%
- 약정 99.9%를 지켰습니다.
- 화면 공유 장애는 핵심 기능이 아니어서 뺐습니다.

■ 자료 3. 서비스 수준 약정 발췌
[서비스 수준 약정]

- 월 가용성 99.9% 이상을 보장합니다.
- 회의 접속, 음성, 영상, 화면 공유 가운데 하나라도 쓸 수 없으면 장애로 봅니다.
- 72시간 전에 알린 점검은 장애 시간에서 뺍니다.
- 약정을 어긴 달은 이용 요금의 10%를 감면합니다.

■ 자료 4. 점검 공지 기록
[5월 26일 점검 공지 기록]

- 공지 발송: 5월 23일 10:00
- 점검 시작: 5월 26일 02:00
- 공지부터 점검까지 64시간

■ 자료 5. 고객사 요금 현황
[약정 고객 요금 현황]

- 약정 고객 수: 220곳
- 약정 고객의 5월 이용 요금 합계: 330,000,000원',
    '자료를 검토해 가용성 보고의 계산이 약정의 기준에 맞는지 확인하고, 다시 계산한 가용성과 감면 규모, 고객 대응 방안을 기술 보고서로 작성하세요.',
    '- 약정은 화면 공유를 쓸 수 없는 것도 장애로 보는데 보고는 이를 뺐습니다. (자료: "- 화면 공유 장애는 핵심 기능이 아니어서 뺐습니다.")
- 점검 공지가 약정의 72시간보다 늦어 점검 시간도 장애 시간에 넣어야 합니다. (자료: "- 공지부터 점검까지 64시간")
- 장애 시간을 약정대로 세면 가용성이 약정에 못 미칩니다. (자료: "- 가용성: 99.91%")',
    '38 + 95 + 120 = 253
44,640 - 253 = 44,387
64 < 72
253 > 38
330,000,000 * 10% = 33,000,000',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '서비스 가용성 보고의 계산 기준과 실제 장애 시간 대조')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '장애 기록에서 화면 공유 장애의 지속 시간을 찾았는가', '95', NULL, 15),
    ('FIND', '점검 공지 기록에서 공지부터 점검까지의 시간을 찾았는가', '64', NULL, 10),
    ('JUDGE', '보고의 계산이 약정의 기준에 맞는지 확인했는가', NULL, '["화면 공유 장애를 뺀 것이 약정의 장애 정의와 다름을 짚는다", "점검 공지가 약정의 기한보다 늦었다는 점을 계산으로 보인다", "약정대로 장애 시간을 다시 합산한다"]', 25),
    ('JUDGE', '다시 계산한 가용성으로 약정 준수 여부를 판단했는가', NULL, '["전체 시간에서 장애 시간을 빼 가용성을 구한다", "약정의 가용성에 못 미친다는 결론을 낸다"]', 20),
    ('JUDGE', '감면 규모를 계산했는가', NULL, '["약정 고객의 요금 합계에 감면 비율을 곱한다", "감면이 요청한 고객뿐 아니라 약정 고객 전체에 해당하는지 판단한다"]', 15),
    ('JUDGE', '고객 대응 방안을 냈는가', NULL, '["가용성 보고를 정정해 알린다", "가용성 계산 기준을 약정과 같게 맞추는 절차를 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '원본 서버 전송 요금 급증 원인 분석',
    '■ 상황
월 영상 재생 4,000만 회 규모의 직원 110명 규모의 요리 영상 플랫폼 회사입니다. 이번 달 원본 서버의 전송 요금이 지난달의 네 배 가까이 나왔다는 재무팀 연락을 받았습니다. 플랫폼팀이 콘텐츠 전송망의 캐시 상태를 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 전송망 요청 집계
[영상 조각 요청 집계, 하루 평균]

기간 | 전체 요청 수 | 캐시에서 응답한 수 | 원본 서버로 간 수
5월 | 80,000,000 | 76,000,000 | 4,000,000
6월 | 80,000,000 | 64,800,000 | 15,200,000

■ 자료 2. 영상 주소 생성 코드
// player/url.js (2026-05-30 배포)
export function segmentUrl(videoId, seq, user) {
  // 시청 통계를 위해 사용자 번호를 주소에 붙임
  return `/v/${videoId}/${seq}.ts?uid=${user.id}`;
}

■ 자료 3. 전송망 캐시 설정
# cdn/cache.yml
cache-key: full-url-with-query
ttl-seconds: 86,400
ignore-query-params: []

■ 자료 4. 전송 요금 내역
[원본 서버 전송 요금]

- 원본 서버로 간 요청 1,000,000건당 요금: 9,000원
- 5월 하루 평균 요금: 36,000원
- 6월 하루 평균 요금: 136,800원

■ 자료 5. 전송망 운영 기준
[전송망 운영 기준]

- 영상 조각의 캐시 적중률은 95% 이상을 유지합니다.
- 사용자마다 달라지는 값은 캐시 구분 값에 넣지 않습니다.
- 적중률이 5%포인트 넘게 떨어지면 원인을 조사합니다.',
    '자료를 검토해 원본 서버의 전송 요금이 늘어난 원인을 캐시 적중률의 변화로 설명하고, 늘어난 비용과 설정이나 코드를 어떻게 고칠지 기술 보고서로 작성하세요.',
    '- 주소에 사용자 번호가 붙어 같은 영상 조각도 사용자마다 주소가 달라졌습니다. (자료: "return `/v/${videoId}/${seq}.ts?uid=${user.id}`;")
- 캐시가 주소 전체로 구분하므로 사용자마다 따로 저장되어 처음 요청은 모두 원본 서버로 갑니다. (자료: "cache-key: full-url-with-query")
- 요청 수는 같은데 원본 서버로 간 요청이 네 배 가까이 늘었습니다. (자료: "6월 | 80,000,000 | 64,800,000 | 15,200,000")',
    '76,000,000 / 80,000,000 = 95%
64,800,000 / 80,000,000 = 81%
15,200,000 - 4,000,000 = 11,200,000
136,800 - 36,000 = 100,800
100,800 * 30 = 3,024,000',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '원본 서버 전송 요금 급증 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '요청 집계에서 6월에 원본 서버로 간 하루 평균 요청 수를 찾았는가', '15,200,000', NULL, 15),
    ('FIND', '요금 내역에서 6월 하루 평균 요금을 찾았는가', '136,800', NULL, 10),
    ('JUDGE', '요금이 늘어난 원인을 적중률의 변화로 설명했는가', NULL, '["두 달의 캐시 적중률을 각각 계산한다", "6월의 적중률이 운영 기준에 못 미친다는 점을 보인다", "주소에 사용자 번호가 붙은 코드와 주소 전체로 구분하는 캐시 설정을 함께 원인으로 든다"]', 25),
    ('JUDGE', '늘어난 비용을 계산했는가', NULL, '["원본 서버로 간 요청이 얼마나 늘었는지 계산한다", "하루 요금의 차이를 구하고 한 달로 환산한다"]', 20),
    ('JUDGE', '설정이나 코드를 어떻게 고칠지 제안했는가', NULL, '["사용자 번호를 주소에서 빼거나 캐시 구분 값에서 그 항목을 무시하게 한다", "시청 통계는 다른 방법으로 모은다", "고친 뒤 적중률이 돌아오는지 확인한다"]', 20),
    ('JUDGE', '재발 방지 방법을 냈는가', NULL, '["적중률이 떨어지면 알리는 장치를 둔다", "주소 형식을 바꾸는 변경에 전송망 영향 검토를 넣는다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '지역 전환 훈련의 요청 실패 원인 분석',
    '■ 상황
국내 두 지역에 서버를 둔 직원 135명 규모의 온라인 증권 정보 서비스 회사입니다. 지난달 한 지역이 멈춘 상황을 가정한 전환 훈련에서, 전환한 뒤에도 한 시간 가까이 요청 실패가 이어졌습니다. 플랫폼팀이 원인을 분석하려고 아래 자료를 모았습니다.

■ 자료 1. 주소 안내 서버 설정
; dns/zone.conf (2025-11-20 수정)
api.stock-info.example.  3600  IN  A  203.0.113.10
; 예비 지역 주소: 198.51.100.20
; 전환 방식: 위 주소를 예비 지역 주소로 바꿈

■ 자료 2. 전환 훈련 경과 기록
[2026-05-23 지역 전환 훈련]

10:00:00 주 지역 정지를 가정하고 주소를 예비 지역으로 바꿈
10:05:00 예비 지역 서버 정상 확인
10:55:00 정지된 주 지역으로 가는 요청이 사라짐
전환 뒤 55분 동안 정지된 주 지역으로 간 요청 비율: 38%

■ 자료 3. 훈련 시간대 요청량
[api 요청량, 2026-05-23 10시대]

항목 | 값
분당 평균 요청 수 | 2,000
전환 뒤 55분 동안 실패한 요청 수 | 41,800

■ 자료 4. 재해 대응 설계 문서
[지역 전환 설계]

- 주소 정보의 유효 시간은 60초로 둡니다.
- 전환 뒤 2분 안에 모든 요청이 예비 지역으로 가야 합니다.
- 유효 시간을 바꿀 때는 전환 시간을 다시 계산합니다.

■ 자료 5. 2025년 11월 변경 메모
[변경 메모]

- 주소 안내 서버의 조회 요금을 줄이려고 유효 시간을 늘렸습니다.
- 전환 시간에 주는 영향은 검토하지 않았습니다.',
    '자료를 검토해 전환 뒤에도 요청 실패가 이어진 원인을 숫자로 설명하고, 설정을 어떻게 고칠지와 실제 장애였다면 생겼을 영향을 기술 보고서로 작성하세요.',
    '- 주소 정보의 유효 시간이 설계 값의 60배라 주소를 바꿔도 예전 주소가 한 시간 동안 쓰입니다. (자료: "api.stock-info.example.  3600  IN  A  203.0.113.10")
- 전환한 지 55분이 지나서야 예전 주소로 가는 요청이 없어졌습니다. (자료: "10:55:00 정지된 주 지역으로 가는 요청이 사라짐")
- 요금을 줄이려고 유효 시간을 늘리면서 전환 시간을 다시 계산하지 않았습니다. (자료: "- 전환 시간에 주는 영향은 검토하지 않았습니다.")',
    '3600 / 60 = 60
3600 != 60
2,000 * 38% * 55 = 41,800
55 > 2',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '지역 전환 훈련의 요청 실패 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '주소 안내 서버 설정에 적힌 유효 시간 값을 찾았는가', '3600', NULL, 15),
    ('FIND', '요청량 자료에서 전환 뒤 55분 동안 실패한 요청 수를 찾았는가', '41,800', NULL, 15),
    ('JUDGE', '요청 실패가 이어진 원인을 숫자로 설명했는가', NULL, '["설정의 유효 시간과 설계의 유효 시간을 나란히 인용한다", "유효 시간을 분으로 바꿔 훈련 경과의 시간과 견준다", "변경 메모를 원인으로 든다"]', 25),
    ('JUDGE', '실패 규모를 계산으로 확인했는가', NULL, '["분당 요청 수와 예전 주소로 간 비율, 시간을 곱해 실패한 요청 수를 구한다", "기록된 실패 수와 맞는지 확인한다"]', 20),
    ('JUDGE', '설정을 어떻게 고칠지 제안했는가', NULL, '["유효 시간을 설계 값으로 되돌린다", "조회 요금이 늘어나는 점을 어떻게 다룰지 적는다", "고친 뒤 다시 훈련해 전환 시간을 잰다"]', 15),
    ('JUDGE', '실제 장애였다면 생겼을 영향을 다뤘는가', NULL, '["설계의 전환 시간과 훈련의 전환 시간을 견준다", "고객에게 미쳤을 영향을 적는다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '밤마다 울린 오류율 경보의 원인 분석',
    '■ 상황
하루 요청 200만 건을 처리하는 직원 118명 규모의 지도 길 찾기 서비스 회사입니다. 지난주 오류율 경보가 밤마다 울려 당직자가 14번 호출되었는데, 확인해 보면 서비스는 정상이었습니다. 플랫폼팀이 오류율 계산 과정을 살펴보려고 아래 자료를 모았습니다.

■ 자료 1. 기록 수집 설정
# logging/collector.yml (2026-06-01 수정)
sampling:
  success-requests: 10%
  error-requests: 100%
destination: log-warehouse

■ 자료 2. 6월 10일 요청과 수집 집계
[route-api 2026-06-10 하루]

항목 | 값
실제 요청 수(앞단 장비 기준) | 2,000,000
기록 창고에 수집된 요청 기록 수 | 200,000
기록 창고에 수집된 오류 기록 수 | 18,000

■ 자료 3. 경보 화면 계산식
-- alert/error_rate.sql
SELECT
  COUNT(*) FILTER (WHERE status >= 500) * 100.0 / COUNT(*)
    AS error_rate
FROM log_warehouse.requests
WHERE ts > now() - interval ''10 minutes'';
-- error_rate 가 5 를 넘으면 당직자 호출

■ 자료 4. 6월 1일 변경 메모
[변경 메모]

- 기록 저장 비용을 줄이려고 성공한 요청은 일부만 수집합니다.
- 오류는 원인 분석을 위해 전부 수집합니다.
- 오류율 계산식은 바꾸지 않았습니다.

■ 자료 5. 경보 운영 기준
[경보 운영 기준]

- 오류율이 5%를 넘으면 당직자를 호출합니다.
- 오류율은 실제 요청 수를 분모로 계산합니다.
- 잘못 울린 경보가 한 주에 3번을 넘으면 규칙을 고칩니다.',
    '자료를 검토해 경보가 잘못 울린 원인을 계산으로 설명하고, 오류율 계산을 어떻게 고칠지와 기록 수집 방식에 대한 의견을 기술 보고서로 작성하세요.',
    '- 성공한 요청은 열 건 중 한 건만 수집해 기록 창고의 요청 기록 수가 실제의 10분의 1입니다. (자료: "success-requests: 10%")
- 오류는 전부 수집되어 줄어든 분모로 나누면 오류율이 실제의 열 배 가까이 나옵니다. (자료: "기록 창고에 수집된 오류 기록 수 | 18,000")
- 수집 비율을 바꾸고도 계산식을 그대로 두어 경보 기준을 넘게 되었습니다. (자료: "- 오류율 계산식은 바꾸지 않았습니다.")',
    '200,000 / 2,000,000 = 10%
18,000 / 200,000 = 9%
18,000 / 200,000 > 5%
18,000 / 2,000,000 < 5%
14 > 3',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '밤마다 울린 오류율 경보의 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '집계에서 기록 창고에 수집된 요청 기록 수를 찾았는가', '200,000', NULL, 15),
    ('FIND', '집계에서 기록 창고에 수집된 오류 기록 수를 찾았는가', '18,000', NULL, 15),
    ('JUDGE', '경보가 잘못 울린 원인을 계산으로 설명했는가', NULL, '["수집된 기록으로 계산한 오류율을 구한다", "실제 요청 수로 계산한 오류율을 구해 견준다", "성공 요청과 오류 요청의 수집 비율이 다르다는 설정을 원인으로 든다"]', 25),
    ('JUDGE', '운영 기준과 견주었는가', NULL, '["오류율의 분모가 실제 요청 수여야 한다는 기준을 인용한다", "잘못 울린 경보 횟수가 규칙을 고쳐야 하는 기준을 넘었다는 점을 적는다"]', 15),
    ('JUDGE', '오류율 계산을 어떻게 고칠지 제안했는가', NULL, '["수집 비율을 되돌려 곱하거나 앞단 장비의 요청 수를 분모로 쓰는 방법을 적는다", "고친 계산으로 그날의 오류율이 얼마인지 보인다"]', 20),
    ('JUDGE', '기록 수집 방식에 대한 의견을 냈는가', NULL, '["비용 절감과 지표 정확도 사이의 절충을 다룬다", "수집 비율을 바꿀 때 영향을 받는 계산식을 함께 점검하는 절차를 제안한다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '데이터베이스 복구 훈련 결과와 목표 시간 검토',
    '■ 상황
회원 150만 명의 진료 기록을 보관하는 직원 140명 규모의 건강 관리 앱 회사입니다. 분기마다 데이터베이스 복구 훈련을 하고 결과를 경영진에 보고합니다. 이번 분기 보고서의 복구 시간이 훈련 기록과 다르다는 감사팀 지적이 있어 플랫폼팀이 아래 자료를 모았습니다.

■ 자료 1. 복구 훈련 실행 기록
[2분기 복구 훈련 실행 기록, 2026-06-10]

단계 | 걸린 시간(분)
백업 파일 내려받기 | 75
데이터베이스 복원 | 95
서비스 연결 확인 | 20

■ 자료 2. 2분기 복구 훈련 보고서
[2분기 복구 훈련 보고서 요약]

- 복구에 걸린 시간: 110분
- 목표 복구 시간 120분 안에 완료
- 백업 주기: 하루 1회, 매일 02:00
- 개선 필요 사항: 없음

■ 자료 3. 재해 복구 목표 문서
[재해 복구 목표]

- 목표 복구 시간: 장애 뒤 120분 안에 서비스를 다시 엽니다.
- 목표 복구 시점: 잃을 수 있는 데이터는 최대 4시간 분량입니다.
- 목표를 넘으면 다음 분기 안에 개선 계획을 냅니다.

■ 자료 4. 백업 작업 설정
# db-backup/schedule.yml
type: full
interval-hours: 24
start-time: "02:00"
storage: cold-archive
retention-days: 35

■ 자료 5. 보고서 작성 메모
[보고서 작성 메모]

- 백업 파일 내려받기는 보관소 사정이라 복구 시간에서 뺐습니다.
- 복원과 연결 확인만 더해 보고했습니다.',
    '자료를 검토해 보고서의 복구 시간이 맞는지 확인하고, 두 가지 복구 목표를 지금 설정으로 지킬 수 있는지 판단한 뒤 개선안을 담은 기술 보고서를 작성하세요.',
    '- 보고서의 시간은 백업 파일을 내려받는 단계를 뺀 값이라 실제 복구 시간보다 짧습니다. (자료: "- 복구에 걸린 시간: 110분")
- 백업 주기가 잃을 수 있는 데이터의 목표 분량보다 길어 목표 복구 시점을 지킬 수 없습니다. (자료: "interval-hours: 24")
- 백업을 꺼내는 데 오래 걸리는 보관소에 두어 내려받기만 75분이 걸렸습니다. (자료: "storage: cold-archive")',
    '75 + 95 + 20 = 190
190 > 120
95 + 20 = 115
190 != 110
24 > 4',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '데이터베이스 복구 훈련 결과와 목표 시간 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '훈련 실행 기록에서 백업 파일 내려받기에 걸린 시간을 찾았는가', '75', NULL, 15),
    ('FIND', '보고서에 적힌 복구에 걸린 시간을 찾았는가', '110', NULL, 15),
    ('JUDGE', '보고서의 복구 시간이 맞는지 확인했는가', NULL, '["실행 기록의 세 단계를 더해 실제 복구 시간을 구한다", "보고서의 시간과 다름을 짚고 어떤 단계가 빠졌는지 밝힌다", "실제 복구 시간이 목표를 넘는다는 점을 보인다"]', 25),
    ('JUDGE', '목표 복구 시점을 지킬 수 있는지 판단했는가', NULL, '["백업 주기와 잃을 수 있는 데이터의 목표 분량을 견준다", "지금 설정으로는 지킬 수 없다는 판단을 적는다"]', 15),
    ('JUDGE', '개선안을 제안했는가', NULL, '["백업을 더 빨리 꺼낼 수 있는 보관 방법을 든다", "백업 주기를 줄이거나 변경분을 자주 백업하는 방법을 든다", "개선 뒤 다시 훈련해 확인할 값을 정한다"]', 20),
    ('JUDGE', '보고 방식의 문제를 짚었는가', NULL, '["개선 필요 사항이 없다는 보고가 목표 문서와 맞지 않음을 적는다", "복구 시간에 넣을 단계를 기준으로 정하자고 제안한다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '저녁 시간대 서버 자동 증설 한도 재검토',
    '■ 상황
동시 접속 8만 명 규모의 실시간 퀴즈 앱을 운영하는 직원 105명 규모의 게임 회사입니다. 지난 금요일 저녁 행사 때 접속이 몰리면서 응답 실패가 20분 동안 이어졌습니다. 플랫폼팀이 자동 증설 설정을 다시 살펴보려고 아래 자료를 모았습니다.

■ 자료 1. 자동 증설 설정
# quiz-api/autoscale.yml (2026-04-22 수정)
min-instances: 4
max-instances: 8
scale-up:
  cpu-threshold: 80
  cooldown-seconds: 600

■ 자료 2. 부하 시험 결과
[quiz-api 부하 시험, 2026-03]

- 인스턴스 한 대가 안정적으로 처리하는 요청: 초당 150건
- 그 이상에서는 응답 시간이 급격히 늘어남

■ 자료 3. 행사 당일 요청 기록
[2026-06-12 저녁 요청 기록]

시각 | 초당 요청 | 인스턴스 수 | 실패율
19:50 | 700 | 5 | 0%
20:00 | 1,650 | 5 | 41%
20:10 | 1,650 | 8 | 27%
20:20 | 900 | 8 | 0%

■ 자료 4. 서비스 용량 설계 문서
[퀴즈 서비스 용량 설계]

- 행사 때 최대 요청은 초당 1,800건으로 가정합니다.
- 최대 인스턴스는 12대로 둡니다.
- 증설 뒤 다음 증설까지 기다리는 시간은 120초로 둡니다.

■ 자료 5. 4월 22일 변경 메모
[변경 메모]

- 비용 절감을 위해 최대 인스턴스와 증설 대기 시간을 조정했습니다.
- 평소 저녁 요청은 초당 700건 안팎이라 문제없다고 판단했습니다.
- 행사 일정은 확인하지 않았습니다.',
    '자료를 검토해 행사 때 응답 실패가 이어진 원인을 처리 용량 계산으로 설명하고, 자동 증설 설정을 어떻게 바꿀지와 행사 전 점검 절차를 기술 보고서로 작성하세요.',
    '- 최대 인스턴스가 설계 값보다 적어 다 늘려도 행사 때 요청을 감당하지 못합니다. (자료: "max-instances: 8")
- 증설 뒤 대기 시간이 길어 요청이 몰린 뒤 10분 동안 인스턴스가 늘지 않았습니다. (자료: "cooldown-seconds: 600")
- 최대 대수까지 늘어난 뒤에도 요청이 처리 용량을 넘어 실패가 이어졌습니다. (자료: "20:10 | 1,650 | 8 | 27%")',
    '150 * 8 = 1,200
1,200 < 1,650
150 * 5 = 750
150 * 12 = 1,800
600 / 60 = 10
600 != 120',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = 'DevOps'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '저녁 시간대 서버 자동 증설 한도 재검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '요청 기록에서 행사 때 초당 최대 요청 수를 찾았는가', '1,650', NULL, 15),
    ('FIND', '부하 시험 결과에서 인스턴스 한 대의 초당 처리 건수를 찾았는가', '150', NULL, 15),
    ('JUDGE', '응답 실패 원인을 처리 용량 계산으로 설명했는가', NULL, '["한 대의 처리 건수에 최대 인스턴스 수를 곱해 최대 처리 용량을 구한다", "그 값이 행사 때 요청보다 작다는 점을 보인다", "20시에 인스턴스가 늘지 않은 이유를 증설 대기 시간으로 설명한다"]', 25),
    ('JUDGE', '설계 문서와 현재 설정을 견주었는가', NULL, '["최대 인스턴스 수를 나란히 인용한다", "증설 대기 시간을 나란히 인용한다"]', 15),
    ('JUDGE', '자동 증설 설정을 어떻게 바꿀지 제안했는가', NULL, '["행사 요청을 감당하는 인스턴스 수를 계산해 제시한다", "평소 비용을 늘리지 않으면서 행사 때만 한도를 올리는 방법을 적는다"]', 15),
    ('JUDGE', '행사 전 점검 절차를 제안했는가', NULL, '["행사 일정을 플랫폼팀이 미리 받는 절차를 둔다", "행사 전에 인스턴스를 미리 늘려 두는 방법을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 보안 / 초급 (6개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '무선 공유기 관리 화면 설정 점검',
    '■ 상황
직원 22명이 일하는 동네 치과 여섯 곳의 연합 사무국입니다. 한 지점에서 낯선 기기가 내부 통신망에 붙어 있었다는 신고가 들어왔습니다. 보안을 맡은 사무국 직원이 지점 공유기의 설정을 본부 기준과 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 신고 지점 공유기 설정 화면
[성북점 공유기 설정, 2026-06-10 조회]

항목 | 값
무선 암호 방식 | WPA2
무선 암호 길이 | 8
관리 화면 암호 | 출고 때 값 그대로
손님용 통신망 분리 | 꺼짐

■ 자료 2. 지점 통신망 보안 기준
[지점 통신망 보안 기준]

- 무선 암호는 12자 이상으로 합니다.
- 관리 화면 암호는 설치할 때 바꿉니다.
- 손님용 통신망은 진료용 통신망과 분리합니다.
- 암호는 6개월마다 바꿉니다.

■ 자료 3. 접속 기기 목록
[성북점 접속 기기 목록, 2026-06-10]

- 등록된 진료용 기기: 14대
- 접속 중인 기기: 19대
- 미등록 기기의 접속 시작: 2026-06-07 이후',
    '자료를 검토해 신고 지점의 공유기 설정을 보안 기준에 비추어 점검하고, 지금 할 조치를 우선순위와 함께 적은 글을 작성하세요.',
    '- 관리 화면 암호를 바꾸지 않아 누구나 설정을 볼 수 있는 상태입니다. (자료: "관리 화면 암호 | 출고 때 값 그대로")
- 손님이 쓰는 통신망과 진료용 통신망이 나뉘어 있지 않습니다. (자료: "손님용 통신망 분리 | 꺼짐")
- 등록된 기기보다 5대 많은 기기가 접속해 있습니다. (자료: "- 접속 중인 기기: 19대")',
    '19 - 14 = 5
8 < 12',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '무선 공유기 관리 화면 설정 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '접속 기기 목록에서 접속 중인 기기 수를 찾았는가', '19', NULL, 25),
    ('JUDGE', '설정을 보안 기준에 비추어 점검했는가', NULL, '["무선 암호 길이가 기준보다 짧다는 점을 짚는다", "관리 화면 암호를 바꾸지 않은 점을 짚는다", "손님용 통신망이 분리되지 않은 점을 짚는다"]', 30),
    ('JUDGE', '미등록 기기의 규모를 확인했는가', NULL, '["접속 중인 기기 수에서 등록된 기기 수를 뺀다", "미등록 기기가 접속을 시작한 때를 든다"]', 25),
    ('JUDGE', '지금 할 조치를 우선순위와 함께 정했는가', NULL, '["관리 화면 암호와 무선 암호를 먼저 바꾼다", "손님용 통신망을 분리한다", "다른 지점도 같은 항목을 점검한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '퇴사자 계정 정리 현황 확인',
    '■ 상황
직원 140명이 일하는 여행 상품 기획 회사입니다. 분기 보안 점검에서 퇴사한 직원의 계정이 남아 있지 않은지 확인하라는 요청을 받았습니다. 보안 담당자가 인사팀의 퇴사자 명단과 계정 관리 화면의 처리 기록을 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 2분기 퇴사자 명단 요약
[2분기 퇴사자 명단 요약, 인사팀]

월 | 퇴사자 수
4월 | 6
5월 | 9
6월 | 8

■ 자료 2. 계정 정지 처리 기록
[2분기 계정 정지 처리 기록, 계정 관리 화면]

- 퇴사 사유로 정지한 계정: 16개
- 처리 담당: 전산팀
- 마지막 처리일: 2026-06-05

■ 자료 3. 계정 관리 규정
[계정 관리 규정]

- 퇴사자의 계정은 퇴사일에 정지합니다.
- 인사팀은 퇴사가 확정되면 전산팀에 알립니다.
- 분기마다 퇴사자 명단과 정지 기록을 대조합니다.',
    '자료를 검토해 퇴사자 계정이 모두 정지되었는지 확인하고, 남은 계정에 대한 조치와 절차에서 고칠 점을 정리한 글을 작성하세요.',
    '- 정지한 계정 수가 퇴사자 수보다 7개 적어 정지되지 않은 계정이 남아 있습니다. (자료: "- 퇴사 사유로 정지한 계정: 16개")',
    '6 + 9 + 8 = 23
23 - 16 = 7
23 != 16',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '퇴사자 계정 정리 현황 확인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '정지 처리 기록에서 퇴사 사유로 정지한 계정 수를 찾았는가', '16', NULL, 25),
    ('JUDGE', '퇴사자 계정이 모두 정지되었는지 계산으로 확인했는가', NULL, '["월별 퇴사자 수를 더한다", "정지한 계정 수와 견줘 남은 계정 수를 구한다"]', 30),
    ('JUDGE', '남은 계정에 대한 조치를 정했는가', NULL, '["정지되지 않은 계정을 찾아 바로 정지한다", "퇴사 뒤 그 계정으로 접속한 기록이 있는지 확인한다"]', 25),
    ('JUDGE', '절차에서 고칠 점을 적었는가', NULL, '["인사팀이 전산팀에 알리는 단계가 빠지지 않게 한다", "마지막 처리일 뒤의 퇴사자가 빠졌을 수 있다는 점을 짚는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '업무용 컴퓨터 보안 갱신 적용 현황 보고 확인',
    '■ 상황
직원 120명이 일하는 회계 법인입니다. 지난달 공지된 보안 갱신을 모든 업무용 컴퓨터에 적용했다는 보고가 올라왔습니다. 외부 감사 준비를 맡은 보안 담당자가 보고 내용을 관리 프로그램의 집계와 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 관리 프로그램 갱신 적용 집계
[업무용 컴퓨터 보안 갱신 적용 집계, 2026-06-12 조회]

부서 | 컴퓨터 수 | 갱신이 적용된 컴퓨터 수
감사 1본부 | 52 | 52
감사 2본부 | 41 | 33
세무본부 | 27 | 20

■ 자료 2. 전산팀 완료 보고
[5월 보안 갱신 적용 완료 보고]

- 적용 대상: 업무용 컴퓨터 120대
- 적용 완료: 120대
- 미적용: 0대

■ 자료 3. 보안 갱신 운영 기준
[보안 갱신 운영 기준]

- 공지된 보안 갱신은 2주 안에 모든 업무용 컴퓨터에 적용합니다.
- 적용하지 못한 컴퓨터는 사유와 함께 보고합니다.
- 완료 보고는 관리 프로그램의 집계를 근거로 합니다.',
    '자료를 검토해 완료 보고가 집계와 맞는지 확인하고, 적용되지 않은 컴퓨터의 규모와 다음 조치를 정리한 글을 작성하세요.',
    '- 완료 보고는 모두 적용했다고 하지만 집계에는 적용되지 않은 컴퓨터가 15대 있습니다. (자료: "- 미적용: 0대")',
    '52 + 41 + 27 = 120
52 + 33 + 20 = 105
120 - 105 = 15
105 != 120',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '업무용 컴퓨터 보안 갱신 적용 현황 보고 확인')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '집계에서 감사 2본부의 갱신이 적용된 컴퓨터 수를 찾았는가', '33', NULL, 15),
    ('FIND', '집계에서 세무본부의 갱신이 적용된 컴퓨터 수를 찾았는가', '20', NULL, 15),
    ('JUDGE', '완료 보고가 집계와 맞는지 계산으로 확인했는가', NULL, '["부서별 적용된 컴퓨터 수를 더한다", "전체 컴퓨터 수에서 빼 적용되지 않은 대수를 구한다"]', 30),
    ('JUDGE', '적용되지 않은 컴퓨터가 어느 부서에 있는지 밝혔는가', NULL, '["부서별로 적용되지 않은 대수를 계산한다", "완료 보고가 사실과 다르다는 점을 적는다"]', 25),
    ('JUDGE', '다음 조치를 정했는가', NULL, '["남은 컴퓨터에 갱신을 적용할 기한을 정한다", "적용하지 못한 사유를 함께 보고하게 한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '사무실 출입 카드 발급 현황 정리',
    '■ 상황
직원 85명이 일하는 건축 설계 사무소입니다. 지난주 퇴근 뒤 시간에 사무실 출입 기록이 남아 있어 총무 겸 보안 담당자가 출입 카드 현황을 확인하게 되었습니다. 담당자는 아래 자료를 모았습니다.

■ 자료 1. 출입 시스템 카드 현황
[출입 시스템 활성 카드 현황, 2026-06-15 조회]

구분 | 활성 카드 수
정직원 | 85
외부 협력사 | 9
임시 방문 | 3
용도 미기재 | 17

■ 자료 2. 인사 기록 요약
[인사 기록 요약, 2026-06-15 기준]

- 재직 중인 정직원: 85명
- 출입이 허가된 외부 협력사 인원: 9명
- 이번 주 임시 방문 등록: 3명

■ 자료 3. 출입 카드 관리 규정
[출입 카드 관리 규정]

- 활성 카드는 인사 기록에 있는 사람에게만 발급합니다.
- 퇴사하거나 계약이 끝난 사람의 카드는 당일에 정지합니다.
- 용도를 적지 않은 카드는 발급하지 않습니다.',
    '자료를 검토해 출입 카드 현황을 인사 기록과 규정에 비추어 점검하고, 지금 할 조치를 적은 글을 작성하세요.',
    '- 인사 기록의 어느 항목에도 해당하지 않는 활성 카드가 있습니다. (자료: "용도 미기재 | 17")',
    '85 + 9 + 3 = 97
85 + 9 + 3 + 17 = 114
114 - 97 = 17',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '사무실 출입 카드 발급 현황 정리')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '카드 현황에서 용도가 적히지 않은 활성 카드 수를 찾았는가', '17', NULL, 25),
    ('JUDGE', '인사 기록에 없는 카드가 있는지 자료 근거로 확인했는가', NULL, '["인사 기록의 인원 합계와 활성 카드 합계를 견준다", "용도가 적히지 않은 카드가 규정에 어긋난다는 점을 짚는다"]', 30),
    ('JUDGE', '지금 할 조치를 정했는가', NULL, '["해당 카드를 정지하거나 소유자를 확인한다", "퇴근 뒤 출입 기록이 이 카드들과 관련 있는지 확인한다"]', 25),
    ('JUDGE', '재발 방지 방법을 적었는가', NULL, '["카드 현황과 인사 기록을 정기적으로 대조한다", "용도 없이 카드가 발급되지 않게 하는 방법을 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '외부에 열린 서버 포트 점검 결과 검토',
    '■ 상황
직원 29명이 일하는 숙박 예약 대행 회사입니다. 분기마다 외부에서 접속할 수 있는 서버 포트를 점검합니다. 이번 분기 점검 보고는 이상 없음으로 올라왔지만, 보안 담당자가 원본 결과와 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 포트 점검 도구 결과
[외부 포트 점검 결과, 2026-06-15, 대상 web-01]

포트 | 상태 | 서비스
22 | 열림 | 원격 접속
80 | 열림 | 웹
443 | 열림 | 웹(보안)
3306 | 열림 | 데이터베이스
6379 | 열림 | 임시 저장소
열린 포트 수: 5

■ 자료 2. 서버 접속 허용 기준
[서버 접속 허용 기준]

- 외부에 여는 포트는 3개입니다. 원격 접속, 웹, 웹(보안)만 허용합니다.
- 데이터베이스와 임시 저장소는 내부망에서만 접속합니다.
- 기준에 없는 포트가 열려 있으면 당일 닫습니다.

■ 자료 3. 2분기 포트 점검 보고
[2분기 포트 점검 보고]

- 점검 대상: web-01
- 열린 포트: 기준에 있는 포트만 확인됨
- 조치 사항: 없음
- 점검자: 운영 담당 노은채',
    '자료를 검토해 점검 보고가 원본 결과와 맞는지 확인하고, 당일에 할 조치와 보고 절차의 개선안을 정리한 글을 작성하세요.',
    '- 내부망에서만 접속해야 하는 데이터베이스 포트가 외부에 열려 있습니다. (자료: "3306 | 열림 | 데이터베이스")
- 열린 포트가 기준의 허용 개수보다 2개 많은데 보고에는 빠졌습니다. (자료: "열린 포트 수: 5")',
    '5 != 3
5 - 3 = 2',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '외부에 열린 서버 포트 점검 결과 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '점검 결과에서 외부에 열려 있는 데이터베이스 포트 번호를 찾았는가', '3306', NULL, 25),
    ('JUDGE', '점검 보고가 원본 결과와 맞는지 확인했는가', NULL, '["점검 결과의 열린 포트 수와 기준의 허용 개수를 견준다", "기준에 없는 포트 두 개가 무엇인지 밝힌다", "보고의 내용이 원본 결과와 다름을 짚는다"]', 30),
    ('JUDGE', '당일에 할 조치를 정했는가', NULL, '["기준에 없는 포트를 닫는다", "열려 있던 동안 외부 접속이 있었는지 확인한다"]', 25),
    ('JUDGE', '보고 절차의 개선안을 냈는가', NULL, '["보고에 원본 결과를 함께 붙이게 한다", "기준과 결과를 자동으로 대조하는 방법을 제안한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'BEGINNER', '로그인 실패 잠금 설정 점검 보고',
    '■ 상황
회원 7만 명인 직원 25명 규모의 중고 책 거래 사이트 회사입니다. 어제 새벽 한 주소에서 로그인 실패가 수백 번 이어졌다는 감시 알림이 왔습니다. 계정 잠금이 걸렸어야 하는데 걸리지 않은 것 같아 보안 담당자가 아래 자료를 모았습니다.

■ 자료 1. 로그인 서버 보안 설정
# auth-api/security.yml (2026-02-03 배포)
login:
  max-failed-attempts: 50
  lock-minutes: 15
  captcha-after-failures: 0

■ 자료 2. 로그인 실패 로그 요약
[auth-api 로그인 실패 요약, 2026-05-20 03:00 ~ 04:00]

접속 주소 | 대상 계정 수 | 실패 횟수
203.0.113.47 | 8 | 312
198.51.100.12 | 1 | 4
192.0.2.90 | 1 | 2

■ 자료 3. 계정 보호 정책
[계정 보호 정책]

- 한 계정에 로그인 실패가 5회 이어지면 그 계정을 15분 동안 잠급니다.
- 실패가 3회 이어지면 자동 입력 방지 문자를 보여 줍니다.
- 설정 값은 정책과 같게 유지합니다.',
    '자료를 검토해 계정 잠금이 걸리지 않은 원인을 정리하고, 설정을 어떻게 고칠지와 영향을 받은 계정에 대한 조치를 보고서로 작성하세요.',
    '- 잠금 기준이 정책보다 열 배 높게 배포되어 계정마다 수십 번씩 시도해도 잠기지 않았습니다. (자료: "max-failed-attempts: 50")
- 한 주소에서 계정 여덟 개에 나누어 시도해 계정마다 실패가 잠금 기준에 못 미쳤습니다. (자료: "203.0.113.47 | 8 | 312")',
    '50 != 5
312 / 8 = 39
39 < 50
39 > 5',
    60, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'BEGINNER' AND e.title = '로그인 실패 잠금 설정 점검 보고')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '보안 설정 파일에 배포된 로그인 실패 잠금 기준 값을 찾았는가', '50', NULL, 25),
    ('JUDGE', '잠금이 걸리지 않은 원인을 자료 근거로 설명했는가', NULL, '["설정의 잠금 기준과 정책의 기준을 나란히 인용한다", "실패 횟수를 계정 수로 나눠 계정당 시도 횟수를 구한다", "그 값이 설정 기준에는 못 미치고 정책 기준은 넘는다는 점을 보인다"]', 30),
    ('JUDGE', '설정을 어떻게 고칠지 정했는가', NULL, '["잠금 기준을 정책 값으로 맞춘다", "자동 입력 방지 문자 설정도 정책대로 켠다"]', 25),
    ('JUDGE', '영향을 받은 계정에 대한 조치를 적었는가', NULL, '["시도 대상이 된 계정의 로그인 성공 여부를 확인한다", "해당 계정 주인에게 비밀번호 변경을 안내한다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 보안 / 중급 (6개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '외부 협력사 원격 접속 권한의 기간 관리 점검',
    '■ 상황
협력사 12곳과 일하는 직원 72명 규모의 물류 관리 솔루션 회사입니다. 계약이 끝난 협력사 직원이 지난주에도 운영 서버에 접속한 기록이 발견되었습니다. 보안팀이 협력사 원격 접속 계정을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 협력사 원격 접속 계정 현황
[협력사 원격 접속 계정 현황, 2026-06-12 조회]

구분 | 계정 수
활성 계정 전체 | 86
계약이 진행 중인 협력사의 계정 | 52
계약이 끝난 협력사의 계정 | 34
만료일이 설정된 계정 | 0

■ 자료 2. 원격 접속 계정 발급 양식
[협력사 원격 접속 계정 발급 양식]

- 협력사 이름
- 담당자 이름과 연락처
- 접속할 서버
- 요청 부서 책임자 서명

■ 자료 3. 협력사 접속 관리 규정
[협력사 접속 관리 규정]

- 계정은 계약 기간까지만 쓸 수 있게 만료일을 넣습니다.
- 계약이 끝나면 계정을 당일 정지합니다.
- 발급 양식에는 계약 종료일을 적습니다.

■ 자료 4. 최근 접속 기록 요약
[계약이 끝난 협력사 계정의 접속 기록, 6월 1주 ~ 2주]

- 접속한 계정 수: 9
- 접속 횟수: 61
- 접속한 서버: 운영 데이터베이스 포함',
    '자료를 검토해 계약이 끝난 협력사 계정이 남아 있는 원인을 현황과 양식으로 설명하고, 지금 할 조치와 발급 절차의 개선안을 보고서로 작성하세요.',
    '- 어느 계정에도 만료일이 없어 계약이 끝나도 계정이 저절로 닫히지 않습니다. (자료: "만료일이 설정된 계정 | 0")
- 발급 양식에 계약 종료일을 적는 칸이 없어 만료일을 넣을 근거가 없습니다. (자료: "- 요청 부서 책임자 서명")
- 활성 계정의 3분의 1 넘게가 계약이 끝난 협력사의 것입니다. (자료: "계약이 끝난 협력사의 계정 | 34")',
    '52 + 34 = 86
86 - 52 = 34
34 > 0',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '외부 협력사 원격 접속 권한의 기간 관리 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '계정 현황에서 계약이 끝난 협력사의 계정 수를 찾았는가', '34', NULL, 15),
    ('FIND', '접속 기록 요약에서 계약이 끝난 협력사 계정의 접속 횟수를 찾았는가', '61', NULL, 15),
    ('JUDGE', '계정이 남아 있는 원인을 현황과 양식으로 설명했는가', NULL, '["만료일이 설정된 계정이 없다는 점을 든다", "발급 양식에 계약 종료일 칸이 없다는 점을 규정과 견준다", "계약이 끝난 협력사의 계정 수를 든다"]', 25),
    ('JUDGE', '지금 할 조치를 정했는가', NULL, '["계약이 끝난 협력사의 계정을 모두 정지한다", "접속한 계정이 무엇을 했는지 기록을 조사한다", "운영 데이터베이스 접속이 있었다는 점을 따로 다룬다"]', 25),
    ('JUDGE', '발급 절차의 개선안을 냈는가', NULL, '["양식에 계약 종료일을 넣고 만료일을 반드시 설정하게 한다", "계약 종료와 계정 정지를 잇는 확인 절차를 둔다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '고객 정보 조회 기록의 이상 조회 점검',
    '■ 상황
가입자 40만 명인 직원 64명 규모의 알뜰 통신 서비스 회사입니다. 유명인의 개인 정보가 유출되었다는 언론 문의를 받고 보안팀이 상담 프로그램의 고객 정보 조회 기록을 살펴보게 되었습니다. 보안팀은 아래 자료를 모았습니다.

■ 자료 1. 상담원별 고객 정보 조회 집계
[5월 상담원별 고객 정보 조회 집계]

상담원 | 처리한 상담 건수 | 고객 정보 조회 건수
A-102 | 1,240 | 1,310
A-117 | 1,180 | 1,225
A-131 | 1,205 | 4,870
A-140 | 1,150 | 1,190

■ 자료 2. 월간 보안 점검 보고
[5월 고객 정보 조회 점검 보고]

- 점검 방법: 상담원 전체의 조회 건수 합계를 지난달과 비교
- 결과: 지난달보다 3% 늘어 이상 없음
- 상담원별 점검은 하지 않았습니다.

■ 자료 3. 고객 정보 조회 규정
[고객 정보 조회 규정]

- 고객 정보는 상담을 처리할 때만 조회합니다.
- 조회 건수가 처리한 상담 건수의 1.5배를 넘는 상담원은 사유를 확인합니다.
- 점검은 상담원별로 합니다.

■ 자료 4. 조회 기록 상세 발췌
[A-131 조회 기록 상세]

- 상담 접수 없이 조회한 건수: 3,640
- 이 가운데 근무 시간 밖 조회: 2,912
- 같은 고객을 여러 번 조회한 사례가 많음',
    '자료를 검토해 월간 점검 보고가 놓친 이상 조회를 규정의 기준으로 찾아내고, 규모와 다음 조치, 점검 방식의 개선안을 보고서로 작성하세요.',
    '- 한 상담원의 조회 건수가 처리한 상담 건수의 네 배를 넘습니다. (자료: "A-131 | 1,205 | 4,870")
- 합계만 비교해 한 사람의 이상 조회가 드러나지 않았습니다. (자료: "- 상담원별 점검은 하지 않았습니다.")',
    '1,205 * 1.5 = 1,807.5
4,870 > 1,807.5
4,870 - 1,205 = 3,665
2,912 / 3,640 = 80%',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '고객 정보 조회 기록의 이상 조회 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '조회 집계에서 조회 건수가 기준을 넘는 상담원의 조회 건수를 찾았는가', '4,870', NULL, 15),
    ('FIND', '조회 기록 상세에서 상담 접수 없이 조회한 건수를 찾았는가', '3,640', NULL, 15),
    ('JUDGE', '이상 조회를 규정의 기준으로 찾아냈는가', NULL, '["상담원마다 조회 건수를 처리한 상담 건수와 견준다", "기준의 배수를 넘는 상담원을 계산으로 가려낸다"]', 20),
    ('JUDGE', '이상 조회의 규모를 밝혔는가', NULL, '["상담 접수 없이 조회한 건수를 든다", "근무 시간 밖 조회가 차지하는 비율을 계산한다"]', 20),
    ('JUDGE', '다음 조치를 정했는가', NULL, '["해당 상담원의 조회 권한을 멈추고 사유를 확인한다", "조회된 고객이 누구인지 확인해 유출 여부를 조사한다"]', 15),
    ('JUDGE', '점검 방식의 개선안을 냈는가', NULL, '["점검을 상담원별로 하게 한다", "기준을 넘으면 바로 알리는 장치를 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '이중 인증 적용률 보고와 예외 계정 검토',
    '■ 상황
직원 240명이 일하는 온라인 교육 콘텐츠 회사입니다. 지난주 한 직원의 사내 계정이 도용되어 내부 문서가 열람되었는데, 그 계정에는 이중 인증이 걸려 있지 않았습니다. 보안팀이 이중 인증 적용 현황을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 계정 종류별 이중 인증 현황
[사내 계정 이중 인증 현황, 2026-06-11 조회]

계정 종류 | 계정 수 | 이중 인증이 켜진 계정 수
정직원 | 240 | 240
계약직과 인턴 | 45 | 12
외부 강사 | 60 | 0
공용 계정 | 15 | 0

■ 자료 2. 보안팀 월간 보고
[5월 보안 현황 보고]

- 이중 인증 적용률: 100%
- 집계 대상: 정직원 계정
- 미적용 계정: 없음

■ 자료 3. 계정 보안 규정
[계정 보안 규정]

- 사내 시스템에 접속하는 모든 계정에 이중 인증을 적용합니다.
- 이중 인증을 적용할 수 없는 계정은 보안 책임자의 승인을 받아 예외로 둡니다.
- 예외 계정은 내부 문서에 접근할 수 없게 합니다.

■ 자료 4. 예외 승인 대장
[이중 인증 예외 승인 대장]

- 승인된 예외: 공용 계정 15개
- 그 밖의 예외 승인 기록: 없음
- 도용된 계정: 계약직 계정 1개, 내부 문서 접근 권한 있음',
    '자료를 검토해 월간 보고의 적용률이 규정의 범위에 맞는지 확인하고, 실제 적용률과 승인 없이 빠진 계정의 규모, 그리고 조치를 보고서로 작성하세요.',
    '- 보고의 적용률은 정직원 계정만 센 값이라 규정의 모든 계정과 범위가 다릅니다. (자료: "- 집계 대상: 정직원 계정")
- 계약직과 인턴 계정 대부분에 이중 인증이 없고 예외 승인도 없습니다. (자료: "계약직과 인턴 | 45 | 12")',
    '240 + 45 + 60 + 15 = 360
240 + 12 = 252
252 != 360
360 - 252 = 108
108 - 15 = 93',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '이중 인증 적용률 보고와 예외 계정 검토')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '현황에서 계약직과 인턴 계정 가운데 이중 인증이 켜진 계정 수를 찾았는가', '12', NULL, 15),
    ('FIND', '현황에서 외부 강사 계정 수를 찾았는가', '60', NULL, 15),
    ('JUDGE', '보고의 적용률이 규정의 범위에 맞는지 확인했는가', NULL, '["모든 계정을 합쳐 실제 적용률을 계산한다", "보고의 값이 정직원 계정만 센 것임을 밝힌다"]', 25),
    ('JUDGE', '승인 없이 빠진 계정의 규모를 계산했는가', NULL, '["이중 인증이 없는 계정 수를 구한다", "승인된 예외를 빼 승인 없이 빠진 계정 수를 구한다"]', 25),
    ('JUDGE', '조치를 정했는가', NULL, '["승인 없이 빠진 계정에 이중 인증을 적용할 기한을 정한다", "적용 전까지 내부 문서 접근을 막는다", "월간 보고의 집계 범위를 모든 계정으로 바꾼다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '자료 공유 링크의 공개 범위와 만료 설정 점검',
    '■ 상황
고객사 150곳의 디자인 시안을 다루는 직원 58명 규모의 브랜드 디자인 회사입니다. 계약이 끝난 고객사의 시안이 검색 사이트에 노출되었다는 연락을 받았습니다. 보안 담당자가 자료 공유 서비스의 링크 설정을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 공유 링크 현황 집계
[자료 공유 링크 현황, 2026-06-10 조회]

구분 | 링크 수
전체 공유 링크 | 2,400
누구나 볼 수 있는 링크 | 540
이 중 만료일이 없는 링크 | 432
이 중 계약이 끝난 고객사 자료 | 126

■ 자료 2. 자료 공유 서비스 기본 설정
# share-service/defaults.yml (2025-09-01 수정)
link:
  default-visibility: anyone
  default-expire-days: 0
  password-required: false

■ 자료 3. 자료 공유 보안 규정
[자료 공유 보안 규정]

- 공유 링크는 지정한 사람만 볼 수 있게 만드는 것을 기본으로 합니다.
- 누구나 볼 수 있는 링크는 30일 뒤에 만료되게 합니다.
- 계약이 끝난 고객사의 자료는 공유를 모두 끊습니다.

■ 자료 4. 분기 보안 점검 보고
[2026년 1분기 자료 공유 점검 보고]

- 점검 항목: 암호가 걸리지 않은 내부 문서
- 점검 결과: 이상 없음
- 공유 링크의 공개 범위와 만료일은 점검 항목에 없습니다.',
    '자료를 검토해 시안이 노출된 원인을 설정과 현황의 숫자로 설명하고, 지금 할 조치와 점검 방식의 개선안을 보고서로 작성하세요.',
    '- 링크를 만들면 기본으로 누구나 볼 수 있게 되어 규정의 기본값과 반대입니다. (자료: "default-visibility: anyone")
- 만료일이 기본으로 없어 한 번 만든 링크가 계속 살아 있습니다. (자료: "default-expire-days: 0")
- 분기 점검이 링크 설정을 보지 않아 문제가 드러나지 않았습니다. (자료: "- 공유 링크의 공개 범위와 만료일은 점검 항목에 없습니다.")',
    '432 / 540 = 80%
540 - 432 = 108
126 > 0',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '자료 공유 링크의 공개 범위와 만료 설정 점검')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '현황 집계에서 누구나 볼 수 있으면서 만료일이 없는 링크 수를 찾았는가', '432', NULL, 15),
    ('FIND', '현황 집계에서 계약이 끝난 고객사 자료의 링크 수를 찾았는가', '126', NULL, 15),
    ('JUDGE', '노출된 원인을 설정과 현황으로 설명했는가', NULL, '["기본 공개 범위와 만료 설정을 규정과 나란히 견준다", "누구나 볼 수 있는 링크 가운데 만료일이 없는 비율을 계산한다", "계약이 끝난 고객사 자료의 링크가 남아 있다는 점을 든다"]', 25),
    ('JUDGE', '지금 할 조치를 우선순위와 함께 정했는가', NULL, '["계약이 끝난 고객사 자료의 공유를 먼저 끊는다", "만료일이 없는 링크에 만료일을 넣거나 공개 범위를 좁힌다", "노출된 고객사에 알린다"]', 25),
    ('JUDGE', '점검 방식의 개선안을 냈는가', NULL, '["기본 설정을 규정에 맞게 바꾼다", "분기 점검 항목에 공개 범위와 만료일을 넣는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '탈퇴 회원 개인정보 삭제 지연 조사',
    '■ 상황
회원 85만 명인 직원 72명 규모의 온라인 가구 대여 서비스 회사입니다. 탈퇴한 지 석 달이 넘었는데 광고 문자를 받았다는 민원이 이번 달에 6건 들어왔습니다. 개인정보 담당자가 탈퇴 회원 정보를 지우는 작업을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 탈퇴 회원 삭제 작업 설정
# member-purge/job.yml (2025-08-11 등록)
target: withdrawn_members
retention-days: 365
schedule: "0 4 * * *"
dry-run: false

■ 자료 2. 탈퇴 회원 보관 현황
[탈퇴 회원 보관 현황, 2026-06-20 집계]

구분 | 회원 수
탈퇴 뒤 30일 이내 | 1,260
탈퇴 뒤 31일 ~ 365일 | 4,820
탈퇴 뒤 365일 초과 | 0

■ 자료 3. 개인정보 처리 방침 발췌
[개인정보 처리 방침 발췌]

- 탈퇴한 회원의 개인정보는 탈퇴 뒤 30일 동안 보관하고 그 뒤 바로 지웁니다.
- 법령에 따라 보관해야 하는 결제 기록은 따로 분리해 보관합니다.
- 탈퇴한 회원에게는 광고를 보내지 않습니다.

■ 자료 4. 광고 문자 발송 대상 조건
-- marketing/sms_target.sql
SELECT phone FROM members
WHERE marketing_agreed = true;
-- 탈퇴 여부 조건 없음',
    '자료를 검토해 탈퇴 회원이 광고 문자를 받은 원인을 정리하고, 바로 지워야 할 정보의 규모와 재발 방지 방법을 보고서로 작성하세요.',
    '- 삭제 작업의 보관 기간이 처리 방침의 기간보다 길게 설정되어 탈퇴 회원 정보가 남아 있습니다. (자료: "retention-days: 365")
- 방침대로라면 이미 지워졌어야 할 탈퇴 회원 정보가 이만큼 남아 있습니다. (자료: "탈퇴 뒤 31일 ~ 365일 | 4,820")
- 광고 발송 대상에서 탈퇴 회원을 빼지 않아 남아 있는 번호로 문자가 나갔습니다. (자료: "-- 탈퇴 여부 조건 없음")',
    '365 != 30
365 > 30
1,260 + 4,820 = 6,080',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '탈퇴 회원 개인정보 삭제 지연 조사')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '삭제 작업 설정에 적힌 보관 기간 값을 찾았는가', '365', NULL, 15),
    ('FIND', '보관 현황에서 방침의 보관 기간을 넘겨 남아 있는 탈퇴 회원 수를 찾았는가', '4,820', NULL, 15),
    ('JUDGE', '광고 문자를 받은 원인을 자료 근거로 설명했는가', NULL, '["삭제 작업의 보관 기간과 처리 방침의 기간을 나란히 인용한다", "발송 대상 조건에 탈퇴 여부가 없다는 점을 든다"]', 20),
    ('JUDGE', '바로 지워야 할 정보의 규모를 밝혔는가', NULL, '["방침의 기간을 넘긴 탈퇴 회원 수를 든다", "결제 기록처럼 따로 보관해야 하는 정보는 구분한다"]', 15),
    ('JUDGE', '바로 할 조치를 정했는가', NULL, '["삭제 작업의 보관 기간을 방침에 맞춘다", "발송 대상에서 탈퇴 회원을 빼도록 조건을 고친다", "민원인에게 안내할 내용을 적는다"]', 20),
    ('JUDGE', '재발 방지 방법을 제안했는가', NULL, '["설정 값을 방침과 정기적으로 대조한다", "남아 있는 탈퇴 회원 수를 지표로 살핀다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'INTERMEDIATE', '관리자 권한 계정 분기 점검 결과 검증',
    '■ 상황
직원 180명이 일하는 물류 관리 소프트웨어 회사입니다. 분기마다 사내 운영 도구의 관리자 권한 계정을 점검해 보고합니다. 이번 분기 보고가 정책 기준에 딱 맞게 나온 것을 이상하게 본 보안팀이 원본 목록과 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 운영 도구 권한 목록 요약
[운영 도구 권한 목록, 2026-06-30 추출]

항목 | 값
전체 계정 수 | 186
관리자 권한 계정 수 | 14
관리자 중 90일 넘게 접속하지 않은 계정 수 | 4

■ 자료 2. 2분기 권한 점검 보고
[2분기 권한 점검 보고]

- 관리자 권한 계정: 10개
- 정책 기준 이내로 조치 사항 없음
- 점검 방법: 최근 90일 안에 접속한 관리자 계정을 셈

■ 자료 3. 권한 관리 정책
[권한 관리 정책]

- 관리자 권한 계정은 10개 이하로 유지합니다.
- 90일 넘게 접속하지 않은 계정의 관리자 권한은 회수합니다.
- 점검은 권한 목록 전체를 기준으로 합니다.

■ 자료 4. 접속하지 않은 관리자 계정 내역
[90일 넘게 접속하지 않은 관리자 계정]

계정 | 마지막 접속일 | 비고
ops-kim | 2026-01-14 | 부서 이동
dev-temp2 | 2025-11-30 | 외주 작업용
qa-admin | 2026-02-02 | 담당자 휴직
batch-old | 2025-09-18 | 예전 배치 작업용',
    '자료를 검토해 권한 점검 보고가 정책에 맞게 작성되었는지 확인하고, 회수할 권한과 점검 방법의 개선안을 보고서로 작성하세요.',
    '- 권한 목록의 관리자 계정 수가 정책의 상한을 넘습니다. (자료: "관리자 권한 계정 수 | 14")
- 접속하지 않은 계정을 빼고 세어 보고된 수가 실제보다 적습니다. (자료: "- 점검 방법: 최근 90일 안에 접속한 관리자 계정을 셈")',
    '14 - 4 = 10
14 > 10
14 != 10',
    90, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'INTERMEDIATE' AND e.title = '관리자 권한 계정 분기 점검 결과 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '권한 목록 요약에서 관리자 권한 계정 수를 찾았는가', '14', NULL, 25),
    ('JUDGE', '보고가 정책에 맞게 작성되었는지 확인했는가', NULL, '["권한 목록의 관리자 계정 수와 보고의 수를 견준다", "보고가 접속하지 않은 계정을 빼고 센 값임을 계산으로 보인다", "정책이 목록 전체를 기준으로 한다는 항목을 인용한다"]', 35),
    ('JUDGE', '회수할 권한을 정했는가', NULL, '["90일 넘게 접속하지 않은 계정 네 개의 관리자 권한을 회수 대상으로 든다", "외주 작업용과 예전 배치 작업용 계정은 삭제까지 검토한다"]', 25),
    ('JUDGE', '점검 방법의 개선안을 냈는가', NULL, '["목록 전체를 세도록 점검 방법을 고친다", "접속하지 않은 계정을 자동으로 찾아 알리는 방법을 제안한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);

-- ===== 보안 / 고급 (10개) =====
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '백업 저장 장치 분실 사고의 초기 보고 검증',
    '■ 상황
고객사 310곳의 회계 자료를 보관하는 직원 104명 규모의 세무 회계 프로그램 회사입니다. 외부 보관소로 옮기던 백업 저장 장치 한 개가 운송 중에 분실되었습니다. 초기 보고는 암호화되어 있어 문제없다고 했지만, 보안팀이 사실을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 백업 작업별 암호화 현황
[백업 작업 암호화 현황, 2026-06-10 조회]

백업 작업 | 대상 고객사 수 | 암호화
backup-a | 120 | 켜짐
backup-b | 105 | 켜짐
backup-c | 85 | 꺼짐

■ 자료 2. 분실 저장 장치 내역
[분실 저장 장치 내역]

- 장치 번호: T-0612-C
- 담긴 백업 작업: backup-c
- 백업 날짜: 2026-06-07
- 운송 업체 인계 뒤 분실 확인

■ 자료 3. 분실 사고 초기 보고
[2026-06-09 분실 사고 초기 보고]

- 백업 자료는 모두 암호화되어 있습니다.
- 자료가 열릴 가능성은 없습니다.
- 고객 통지는 하지 않습니다.

■ 자료 4. 백업 보안 규정
[백업 보안 규정]

- 외부로 나가는 백업은 모두 암호화합니다.
- 암호화되지 않은 자료가 분실되면 해당 고객사에 5일 안에 알립니다.
- 백업 작업을 새로 만들면 암호화 설정을 확인합니다.

■ 자료 5. backup-c 작업 생성 기록
[backup-c 생성 기록]

- 2026-03-02 고객사 증가로 새 백업 작업 생성
- 기존 작업의 설정을 복사하지 않고 새로 작성
- 암호화 설정 확인 기록: 없음',
    '자료를 검토해 초기 보고의 판단이 암호화 현황과 맞는지 확인하고, 영향을 받는 고객사의 규모와 지금 할 조치, 재발 방지 방안을 기술 보고서로 작성하세요.',
    '- 분실된 장치에 담긴 백업 작업은 암호화가 꺼져 있었습니다. (자료: "backup-c | 85 | 꺼짐")
- 초기 보고는 현황을 확인하지 않고 모두 암호화되었다고 적었습니다. (자료: "- 백업 자료는 모두 암호화되어 있습니다.")
- 새 백업 작업을 만들 때 암호화 설정을 확인하지 않았습니다. (자료: "- 암호화 설정 확인 기록: 없음")',
    '120 + 105 + 85 = 310
120 + 105 = 225
310 - 225 = 85',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '백업 저장 장치 분실 사고의 초기 보고 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '현황에서 분실된 장치에 담긴 백업 작업의 대상 고객사 수를 찾았는가', '85', NULL, 20),
    ('JUDGE', '초기 보고의 판단이 현황과 맞는지 확인했는가', NULL, '["분실 장치에 담긴 백업 작업을 내역에서 확인한다", "그 작업의 암호화가 꺼져 있다는 점을 현황으로 보인다", "초기 보고의 내용이 사실과 다름을 짚는다"]', 25),
    ('JUDGE', '영향을 받는 고객사의 규모를 밝혔는가', NULL, '["암호화가 꺼진 작업의 대상 고객사 수를 든다", "전체 고객사에서 차지하는 몫을 계산한다"]', 20),
    ('JUDGE', '지금 할 조치를 정했는가', NULL, '["규정의 기한 안에 해당 고객사에 알린다", "초기 보고를 정정한다", "같은 작업의 다른 저장 장치가 어디에 있는지 확인한다"]', 20),
    ('JUDGE', '재발 방지 방안을 냈는가', NULL, '["암호화가 꺼진 작업을 바로 켠다", "백업 작업을 만들 때 암호화 설정을 확인하는 절차를 지키게 한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '보안 관제 월간 보고와 경보 처리 현황 검증',
    '■ 상황
가맹점 3만 곳의 결제 단말기를 관리하는 직원 119명 규모의 결제 단말 서비스 회사입니다. 지난달 한 가맹점 단말기에서 악성 프로그램이 발견되었는데, 관제 화면에는 3주 전부터 관련 경보가 떠 있었던 것으로 확인되었습니다. 보안팀이 경보 처리 현황을 조사하며 아래 자료를 모았습니다.

■ 자료 1. 5월 관제 경보 처리 집계
[5월 보안 관제 경보 처리 집계]

등급 | 발생 건수 | 처리 건수 | 평균 처리 시간(시간)
긴급 | 180 | 171 | 3
높음 | 1,400 | 910 | 52
보통 | 9,600 | 2,880 | 190

■ 자료 2. 관제 월간 보고
[5월 보안 관제 월간 보고]

- 긴급 경보 처리율: 95%
- 긴급 경보 평균 처리 시간: 3시간
- 관제 업무는 목표를 지키고 있습니다.
- 높음과 보통 등급은 보고 대상이 아닙니다.

■ 자료 3. 관제 운영 기준
[보안 관제 운영 기준]

- 긴급 경보는 4시간 안에, 높음 경보는 24시간 안에 처리합니다.
- 높음 경보의 처리율은 90% 이상을 유지합니다.
- 처리하지 못한 높음 경보가 100건을 넘으면 인력이나 규칙을 조정합니다.

■ 자료 4. 악성 프로그램 사고 경위
[가맹점 단말기 악성 프로그램 사고 경위]

- 5월 6일 해당 단말기에서 높음 등급 경보 발생
- 5월 27일 가맹점 신고로 악성 프로그램 확인
- 그사이 경보는 미처리 목록에 있었음
- 경보 발생부터 확인까지 21일

■ 자료 5. 관제 인력 현황
[관제 인력 현황]

- 관제 인력: 4명
- 한 명이 한 달에 처리할 수 있는 경보: 1,000건
- 5월 처리한 경보 합계: 3,961건',
    '자료를 검토해 월간 보고의 평가가 운영 기준에 맞는지 확인하고, 미처리 경보의 규모와 사고와의 관계, 인력이나 규칙을 어떻게 조정할지 기술 보고서로 작성하세요.',
    '- 높음 등급 경보의 처리율과 처리 시간이 모두 운영 기준에 못 미칩니다. (자료: "높음 | 1,400 | 910 | 52")
- 월간 보고가 긴급 등급만 다뤄 높음 등급의 미처리가 드러나지 않았습니다. (자료: "- 높음과 보통 등급은 보고 대상이 아닙니다.")
- 사고의 경보가 높음 등급으로 3주 동안 처리되지 않았습니다. (자료: "- 경보 발생부터 확인까지 21일")',
    '910 / 1,400 = 65%
910 / 1,400 < 90%
1,400 - 910 = 490
490 > 100
52 > 24
171 + 910 + 2,880 = 3,961',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '보안 관제 월간 보고와 경보 처리 현황 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '처리 집계에서 높음 등급 경보의 처리 건수를 찾았는가', '910', NULL, 15),
    ('FIND', '처리 집계에서 높음 등급 경보의 평균 처리 시간을 찾았는가', '52', NULL, 10),
    ('JUDGE', '월간 보고의 평가가 운영 기준에 맞는지 확인했는가', NULL, '["높음 등급의 처리율을 계산해 기준과 견준다", "높음 등급의 평균 처리 시간을 기준과 견준다", "보고가 긴급 등급만 다뤘다는 점을 짚는다"]', 25),
    ('JUDGE', '미처리 경보의 규모와 사고의 관계를 보였는가', NULL, '["처리하지 못한 높음 경보의 건수를 계산해 조정 기준을 넘는다는 점을 보인다", "사고의 경보가 높음 등급으로 미처리 목록에 있었다는 경위를 든다"]', 20),
    ('JUDGE', '인력이나 규칙을 어떻게 조정할지 제안했는가', NULL, '["인력이 처리할 수 있는 양과 실제 처리량을 견줘 여력이 없다는 점을 보인다", "보통 등급 경보를 줄이는 규칙 조정이나 인력 충원을 근거와 함께 제안한다"]', 20),
    ('JUDGE', '보고 방식의 개선안을 냈는가', NULL, '["높음 등급의 처리율과 미처리 건수를 보고에 넣는다", "오래된 미처리 경보를 따로 살피는 절차를 둔다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '비밀번호 재설정 요청 급증과 요청 제한 설정 분석',
    '■ 상황
회원 150만 명인 직원 97명 규모의 숙박 예약 앱 회사입니다. 지난 주말 요청하지 않은 비밀번호 재설정 문자를 받았다는 고객 문의가 380건 들어왔고, 문자 발송 요금도 평소의 몇 배가 나왔습니다. 보안팀이 재설정 기능의 요청 기록을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 재설정 요청 집계
[비밀번호 재설정 요청, 2026-06-13 ~ 2026-06-14]

항목 | 값
재설정 요청 수 | 96,000
요청을 보낸 접속 주소 수 | 40
요청 대상이 된 전화번호 수 | 96,000
평소 주말 재설정 요청 수 | 1,800

■ 자료 2. 재설정 기능 요청 제한 설정
# auth-api/rate-limit.yml (2026-05-20 수정)
password-reset:
  per-phone-per-hour: 3
  per-ip-per-hour: 0
  captcha: false
# 0은 제한 없음

■ 자료 3. 재설정 기능 보안 설계
[비밀번호 재설정 보안 설계]

- 한 전화번호로는 1시간에 3번까지 요청할 수 있습니다.
- 한 접속 주소에서는 1시간에 20번까지 요청할 수 있습니다.
- 요청이 몰리면 자동 입력 방지 문자를 띄웁니다.

■ 자료 4. 5월 20일 변경 메모
[변경 메모]

- 회사 공용 주소를 쓰는 기업 고객이 재설정을 못 한다는 문의가 있었습니다.
- 접속 주소 기준 제한을 껐습니다.
- 자동 입력 방지 문자는 가입 전환율을 이유로 함께 껐습니다.

■ 자료 5. 문자 발송 요금 내역
[문자 발송 요금]

- 문자 한 건 요금: 15원
- 6월 13일 ~ 14일 재설정 문자 요금: 1,440,000원
- 평소 주말 재설정 문자 요금: 27,000원',
    '자료를 검토해 재설정 요청이 급증한 원인을 설정과 요청 기록의 숫자로 설명하고, 피해 규모와 설정을 어떻게 고칠지, 고객 안내 방안을 기술 보고서로 작성하세요.',
    '- 접속 주소 기준 제한이 꺼져 있어 적은 수의 주소에서 무제한으로 요청할 수 있었습니다. (자료: "per-ip-per-hour: 0")
- 주소 하나가 평균 수천 건을 요청했고 전화번호마다 한 번씩만 요청해 전화번호 기준 제한에도 걸리지 않았습니다. (자료: "요청을 보낸 접속 주소 수 | 40")
- 자동 요청을 막는 마지막 장치도 꺼져 있었습니다. (자료: "- 자동 입력 방지 문자는 가입 전환율을 이유로 함께 껐습니다.")',
    '96,000 / 40 = 2,400
96,000 * 15 = 1,440,000
1,800 * 15 = 27,000
1,440,000 - 27,000 = 1,413,000
96,000 > 1,800',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '비밀번호 재설정 요청 급증과 요청 제한 설정 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '요청 집계에서 이틀 동안의 재설정 요청 수를 찾았는가', '96,000', NULL, 15),
    ('FIND', '요청 집계에서 요청을 보낸 접속 주소 수를 찾았는가', '40', NULL, 15),
    ('JUDGE', '요청이 급증한 원인을 숫자로 설명했는가', NULL, '["요청 수를 접속 주소 수로 나눠 주소 하나의 평균 요청 수를 구한다", "접속 주소 기준 제한이 꺼진 설정을 설계와 견준다", "전화번호마다 한 번씩 요청해 전화번호 기준 제한을 피했다는 점을 설명한다"]', 25),
    ('JUDGE', '피해 규모를 계산했는가', NULL, '["요청 수와 한 건 요금을 곱해 문자 요금을 확인한다", "평소 요금과의 차이를 계산한다"]', 15),
    ('JUDGE', '설정을 어떻게 고칠지 제안했는가', NULL, '["접속 주소 기준 제한을 되살리되 기업 고객 문제를 풀 방법을 함께 적는다", "요청이 몰릴 때 자동 입력 방지 문자를 띄운다"]', 20),
    ('JUDGE', '고객 안내 방안을 냈는가', NULL, '["문자를 받은 고객에게 계정은 안전한지와 할 일을 알린다", "실제로 비밀번호가 바뀐 계정이 있는지 확인한다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '공개 저장소에 노출된 접근 열쇠 사고의 1차 보고 검증',
    '■ 상황
기업 고객 400곳의 계약서를 보관하는 직원 112명 규모의 전자 계약 서비스 회사입니다. 공개 코드 저장소에 회사의 저장소 접근 열쇠가 올라가 있었다는 외부 제보를 받았습니다. 보안팀이 열쇠가 쓰인 기록을 확인하려고 아래 자료를 모았습니다.

■ 자료 1. 접근 열쇠 사용 기록 집계
[열쇠 AK-7731 사용 기록, 2026-06-01 ~ 2026-06-14]

접속 위치 | 파일 내려받기 건수
회사 서버 대역 | 18,400
회사와 무관한 해외 대역 | 6,250
합계 | 24,650

■ 자료 2. 열쇠 발급과 권한 기록
[AK-7731 발급 기록]

- 발급일: 2025-03-10
- 용도: 계약서 미리보기 만들기
- 권한: 계약서 저장소 전체 읽기
- 교체 주기 설정: 없음

■ 자료 3. 공개 저장소 노출 경위
[노출 경위 확인]

- 2026-06-03 협력 개발사가 시험 코드에 열쇠를 넣은 채 공개 저장소에 올림
- 2026-06-14 외부 제보로 알게 됨
- 2026-06-14 열쇠 폐기

■ 자료 4. 보안 사고 1차 보고
[2026-06-14 보안 사고 1차 보고]

- 열쇠는 제보 당일 폐기했습니다.
- 회사 서버 밖에서의 사용은 확인되지 않았습니다.
- 고객 통지는 필요 없는 것으로 판단합니다.

■ 자료 5. 접근 열쇠 관리 규정
[접근 열쇠 관리 규정]

- 열쇠는 90일마다 교체합니다.
- 열쇠에는 용도에 필요한 가장 좁은 권한만 줍니다.
- 열쇠가 노출되면 사용 기록을 접속 위치별로 확인합니다.
- 외부 접속으로 자료가 나갔으면 72시간 안에 고객에게 알립니다.',
    '자료를 검토해 1차 보고의 판단이 사용 기록과 맞는지 확인하고, 자료가 나간 규모와 규정 위반 사항, 지금 할 조치를 기술 보고서로 작성하세요.',
    '- 회사와 무관한 위치에서 수천 건의 내려받기가 있었는데 1차 보고는 외부 사용이 없다고 했습니다. (자료: "회사와 무관한 해외 대역 | 6,250")
- 미리보기 용도에 견줘 권한이 지나치게 넓어 모든 계약서를 읽을 수 있었습니다. (자료: "- 권한: 계약서 저장소 전체 읽기")
- 열쇠를 발급한 뒤 한 번도 교체하지 않았습니다. (자료: "- 교체 주기 설정: 없음")',
    '18,400 + 6,250 = 24,650
24,650 - 18,400 = 6,250
6,250 != 18,400',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '공개 저장소에 노출된 접근 열쇠 사고의 1차 보고 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '사용 기록에서 회사와 무관한 대역의 내려받기 건수를 찾았는가', '6,250', NULL, 20),
    ('JUDGE', '1차 보고의 판단이 사용 기록과 맞는지 확인했는가', NULL, '["접속 위치별 내려받기 건수를 인용한다", "외부 사용이 확인되지 않았다는 보고가 기록과 다름을 짚는다", "전체 내려받기에서 외부 대역이 차지하는 비율을 계산한다"]', 25),
    ('JUDGE', '규정 위반 사항을 짚었는가', NULL, '["교체 주기가 없었다는 점을 규정과 견준다", "용도에 견줘 권한이 넓었다는 점을 든다", "노출된 날부터 알게 된 날까지 며칠이 걸렸는지 적는다"]', 20),
    ('JUDGE', '지금 할 조치를 정했는가', NULL, '["나간 파일이 어느 고객의 것인지 확인한다", "규정의 기한 안에 고객에게 알린다", "같은 열쇠가 다른 곳에 쓰이지 않았는지 확인한다"]', 20),
    ('JUDGE', '재발 방지 방법을 제안했는가', NULL, '["열쇠 권한을 용도에 맞게 좁힌다", "공개 저장소에 열쇠가 올라가면 알아채는 장치를 둔다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '취약점 조치 기한 준수율 보고 검증',
    '■ 상황
금융사 고객 40곳에 서비스를 제공하는 직원 210명 규모의 전자 서명 회사입니다. 고객사 감사에서 지난 분기 취약점 조치 기한 준수율의 근거를 요청받았습니다. 보안팀이 분기 보고서의 수치를 취약점 목록과 대조하려고 아래 자료를 모았습니다.

■ 자료 1. 2분기 취약점 조치 현황
[2분기 취약점 조치 현황, 관리 도구 추출]

등급 | 발견 건수 | 기한 안에 조치한 건수
심각 | 24 | 16
높음 | 36 | 36
보통 | 40 | 40

■ 자료 2. 2분기 보안 보고서 요약
[2분기 보안 보고서 요약]

- 취약점 조치 기한 준수율: 92%
- 목표 90%를 달성했습니다.
- 등급별 준수율은 따로 적지 않았습니다.

■ 자료 3. 취약점 관리 정책
[취약점 관리 정책]

- 심각 등급은 발견 뒤 7일 안에 조치합니다.
- 기한 준수율은 등급별로 계산하고 심각 등급은 90% 이상이어야 합니다.
- 심각 등급이 목표에 못 미치면 고객사에 알립니다.

■ 자료 4. 기한을 넘긴 심각 등급 내역 요약
[기한을 넘긴 심각 등급 취약점]

- 건수: 8
- 평균 조치 기간: 19일
- 주된 사유: 외부 라이브러리 새 버전 검증 지연

■ 자료 5. 고객사 계약 조항 발췌
[서비스 수준 약정 발췌]

- 심각 등급 취약점의 기한 준수율이 90%에 못 미치면 분기 보고에 사유와 개선 계획을 넣습니다.
- 사실과 다른 보고가 확인되면 재감사를 받습니다.',
    '자료를 검토해 분기 보고서의 준수율이 정책에 맞게 계산되었는지 확인하고, 고객사 감사에 어떻게 답할지와 개선 계획을 기술 보고서로 작성하세요.',
    '- 보고서의 준수율은 모든 등급을 합쳐 계산한 값이라 심각 등급의 낮은 준수율이 가려졌습니다. (자료: "- 취약점 조치 기한 준수율: 92%")
- 심각 등급만 계산하면 준수율이 정책의 목표에 크게 못 미칩니다. (자료: "심각 | 24 | 16")
- 기한을 넘긴 심각 등급은 평균 조치 기간이 기한의 두 배를 넘습니다. (자료: "- 평균 조치 기간: 19일")',
    '16 + 36 + 40 = 92
24 + 36 + 40 = 100
92 / 100 = 92%
16 / 24 < 90%
24 - 16 = 8
19 > 7',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '취약점 조치 기한 준수율 보고 검증')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '조치 현황에서 심각 등급을 기한 안에 조치한 건수를 찾았는가', '16', NULL, 15),
    ('FIND', '기한을 넘긴 심각 등급의 평균 조치 기간을 찾았는가', '19', NULL, 15),
    ('JUDGE', '준수율이 정책에 맞게 계산되었는지 확인했는가', NULL, '["보고서의 준수율이 모든 등급을 합친 값임을 계산으로 보인다", "심각 등급의 준수율을 따로 계산한다", "정책이 등급별 계산을 요구한다는 항목을 인용한다"]', 25),
    ('JUDGE', '고객사 감사에 어떻게 답할지 정했는가', NULL, '["심각 등급 준수율이 목표에 못 미친 사실을 그대로 알린다", "약정에 따라 사유와 개선 계획을 넣는다", "기존 보고서를 정정한다"]', 20),
    ('JUDGE', '기한을 넘긴 원인을 분석했는가', NULL, '["기한을 넘긴 건수와 평균 조치 기간을 든다", "외부 라이브러리 검증 지연이라는 사유를 다룬다"]', 10),
    ('JUDGE', '개선 계획을 세웠는가', NULL, '["외부 라이브러리 검증을 빠르게 하는 방법을 제안한다", "등급별 준수율을 매달 살피는 절차를 둔다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '새벽 시간 대량 로그인 시도 대응 평가',
    '■ 상황
회원 220만 명인 직원 160명 규모의 포인트 적립 앱 회사입니다. 지난 토요일 새벽 로그인 시도가 평소의 열 배 넘게 몰렸고, 월요일에 포인트가 사라졌다는 문의가 29건 들어왔습니다. 보안팀이 당시 대응 보고를 다시 검토하려고 아래 자료를 모았습니다.

■ 자료 1. 로그인 시도 집계
[auth-api 로그인 집계, 2026-06-13 03:00 ~ 04:00]

항목 | 값
로그인 시도 수 | 48,000
실패 수 | 47,520
시도에 쓰인 접속 주소 수 | 600
평소 같은 시간대 시도 수 | 3,000

■ 자료 2. 접속 제한 설정
# gateway/rate-limit.yml (2026-03-09 배포)
login:
  per-ip-per-minute: 100
  per-account-per-minute: 5
  block-minutes: 10

■ 자료 3. 당직 대응 보고
[2026-06-13 당직 대응 보고]

- 03:10 로그인 시도 급증 알림 확인
- 접속 제한이 정상 동작해 공격은 전부 차단된 것으로 판단
- 로그인에 성공한 의심 계정: 없음
- 추가 조치 없이 종료

■ 자료 4. 접속 제한 정책
[접속 제한 정책]

- 로그인은 접속 주소 하나에 분당 10회까지 허용합니다.
- 평소와 다른 지역에서 로그인에 성공하면 추가 인증을 요구합니다.
- 공격이 의심되면 로그인에 성공한 계정부터 확인합니다.

■ 자료 5. 포인트 사용 문의 요약
[2026-06-15 고객 문의 요약]

- 본인이 쓰지 않은 포인트 사용 문의 29건
- 문의 계정 모두 6월 13일 새벽에 로그인 성공 기록 있음
- 포인트는 모바일 상품권으로 바뀌어 사용됨',
    '자료를 검토해 당직 대응 보고의 판단이 맞았는지 숫자로 확인하고, 지금 해야 할 조치와 접속 제한 설정의 개선안을 기술 보고서로 작성하세요.',
    '- 시도 수에서 실패 수를 빼면 로그인에 성공한 시도가 수백 건 있었습니다. (자료: "실패 수 | 47,520")
- 접속 주소당 허용 횟수가 정책보다 열 배 높아 주소를 나눠 쓴 시도가 제한에 걸리지 않았습니다. (자료: "per-ip-per-minute: 100")
- 당직 보고는 성공한 시도를 확인하지 않고 전부 차단되었다고 적었습니다. (자료: "- 로그인에 성공한 의심 계정: 없음")',
    '48,000 - 47,520 = 480
48,000 / 600 = 80
80 < 100
100 != 10
48,000 / 3,000 = 16',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '새벽 시간 대량 로그인 시도 대응 평가')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '로그인 집계에서 한 시간 동안의 실패 수를 찾았는가', '47,520', NULL, 15),
    ('FIND', '접속 제한 설정에서 접속 주소당 분당 허용 횟수를 찾았는가', '100', NULL, 15),
    ('JUDGE', '당직 보고의 판단이 맞았는지 숫자로 확인했는가', NULL, '["시도 수에서 실패 수를 빼 성공한 시도 수를 구한다", "성공한 의심 계정이 없다는 보고와 다름을 짚는다", "포인트 문의 계정의 로그인 성공 기록을 근거로 든다"]', 25),
    ('JUDGE', '접속 제한이 막지 못한 이유를 설명했는가', NULL, '["시도 수를 접속 주소 수로 나눠 주소당 시도 수를 구한다", "설정의 허용 횟수와 정책의 허용 횟수를 나란히 인용한다"]', 20),
    ('JUDGE', '지금 해야 할 조치를 정했는가', NULL, '["그 시간대에 로그인에 성공한 계정을 모두 찾아 보호 조치를 한다", "피해 포인트의 처리 방침을 적는다", "해당 회원에게 알릴 내용을 정한다"]', 15),
    ('JUDGE', '설정과 대응 절차의 개선안을 냈는가', NULL, '["접속 주소당 허용 횟수를 정책 값으로 맞춘다", "당직 대응 때 성공한 계정부터 확인하도록 절차를 고친다"]', 10)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '외부 연동 API 키 유출 정황과 호출 급증 원인 분석 보고서 작성',
    '■ 상황
직원 60명이 개발과 운영을 함께 하는 커머스 연동 SaaS 회사입니다. 외부 판매자에게 주문·재고·정산 데이터를 넘기는 API를 운영하며, 파트너사마다 고유한 키를 한 개씩 발급해 씁니다. 지난 10월 말부터 정산 데이터 조회가 실패했다는 파트너사 문의가 들어오기 시작했고, 같은 시점에 사내 게이트웨이 집계에서 알 수 없는 주소로 나가지 않은 외부 호출이 늘었습니다. 보안 담당은 키 발급 기록과 게이트웨이 로그, 운영 회의록을 뒤섞어 확인하다가 오늘까지 원인 정리를 끝내지 못했습니다. 아래 자료를 검토해 유출 경위를 분석하고 오늘 취할 조치와 우선순위를 정해 보고서로 제출합니다.

■ 자료 1. 게이트웨이 접근 로그 요약
# gateway/access/2024-11-04 요약 (KST)

외부 IP 대역 203.***.***.*** / 키 식별자 prefix: pk_live_7f3c

시간대 | 호출 건수 | 200 응답 | 401 응답 | 차단
09시 | 312 | 286 | 26 | 0
10시 | 587 | 541 | 46 | 3
11시 | 640 | 588 | 52 | 7
12시 | 233 | 209 | 24 | 1
13시 | 705 | 651 | 54 | 9
14시 | 891 | 802 | 89 | 14
15시 | 662 | 604 | 58 | 11
16시 | 430 | 397 | 33 | 5
17시 | 288 | 264 | 24 | 2
18시 | 0 | 0 | 0 | 0
합계 | 4748 | 4342 | 406 | 52

# 원시 로그 발췌
[2024-11-04T09:14:22+09:00] WARN auth key=pk_live_7f3c*** ip=203.0.113.44 path=/v1/settlement/daily status=200
[2024-11-04T09:37:58+09:00] WARN auth key=pk_live_7f3c*** ip=203.0.113.44 path=/v1/inventory/bulk status=200
[2024-11-04T14:02:05+09:00] WARN auth key=pk_live_7f3c*** ip=203.

■ 자료 2. API 키 발급 대장
# 파트너사 API 키 관리 표 (2024-11-05 작성본)

| 파트너사 | 키 식별자 prefix | 발급일 | 만료 예정 | 최근 순환 |
| 가메이 유통 | pk_live_7f3c*** | 2024-08-06 | 2024-11-04 | 2회 |
| 하루상사 | pk_live_2b91*** | 2024-10-15 | 2025-01-13 | 1회 |
| 세움물산 | pk_live_5d48*** | 2024-11-02 | 2025-01-31 | 0회 |

비고: 키는 파트너사별 1개만 발급한다. 사내에서 쓰는 테스트 키는 별도 표에서 관리한다.

# 순환 이력 요약
2024-08-06 가메이 유통 1차 발급
2024-10-31 전 파트너사 키 일괄 순환 착수
2024-11-02 세움물산 신규 발급

■ 자료 3. 보안팀 메일
발신: security-team@company-internal.example
수신: infra-team@company-internal.example
제목: [공유] 11월 4일 외부 호출 급증 집계 결과

인프라팀,

어제 하루 동안 게이트웨이에서 기록된 외부 호출은 총 5,120건으로 집계했습니다. 이 중 정산 관련 경로를 호출한 비중이 가장 컸고, 응답 코드가 401로 끝난 요청도 상당수였습니다.

시간대별로는 13시부터 15시 사이에 호출이 몰려 있었습니다. 파트너사 키 중에서도 가메이 유통 건에 속한 키로 들어온 요청이 대부분이었습니다.

다만 같은 기간 사내 네트워크에서 나간 정산 조회는 3건뿐이라, 전량이 외부에서 들어온 호출로 보입니다. 키 재발급 요청 메일이 어제 오후 4시 12분에 한 건 들어와 있어 확인 중입니다.

집계 수치는 게이트웨이 로그를 기준으로 산출했습니다. 회신 주기 전에 키 순환 일정부터 먼저 맞춰 주시면 좋겠습니다.

■ 자료 4. 분기 키 순환 회의록
# 3분기 마지막 키 순환 회의록 (2024-10-31 16:00, 회의실 B)

참석: 인프라팀 3명, 보안 담당 1명, 운영 담당 2명

안건 1. 키 유효기간
모든 파트너사 키는 발급일로부터 90일로 통일한다. 만료 7일 전 담당자에게 메일로 알린다.

안건 2. 현재 사용 중 키 개수
현재 사용 중인 키는 4개라고 정리했다. 세움물산이 이번 주 안에 추가 발급을 요청해 두었다.

안건 3. 순환 착수일
10월 31일에 전 파트너사 키 일괄 순환을 착수하기로 했다. 신규 발급분은 11월 중순까지 반영한다.

안건 4. 유출 문의 대응
정산 조회 실패 문의가 들어온 파트너사에는 재발급 절차를 안내한다. 재발급 요청 메일은 운영 담당이 하루에 한 번 모아서 처리한다.

다음 순환 점검일은 12월 말로 정했다.',
    '자료를 검토해 알 수 없는 외부 호출이 늘어난 경위를 분석하고, 오늘 취할 조치와 우선순위를 정해 보고서 한 부를 제출하세요. 보고서에는 다음을 포함해야 합니다.

1. 시간대별 호출 건수를 합산한 값과 메일에 적힌 총 호출 건수를 각각 적고, 두 수치를 대조한 결과를 설명
2. 키 발급 대장과 회의록에 적힌 키 개수·유효기간 기록을 나란히 비교해, 키 관리 체계의 허점을 지적
3. 유출 경로를 복수의 가설로 나누고 각 가설을 뒷받침하는 자료의 수치를 인용
4. 오늘 취할 조치를 우선순위로 나열하고, 각 조치의 근거가 되는 자료를 명시
5. 키 순환 주정과 담당자 알림 시점을 다시 설계한 안을 제시',
    '- 시간대별 호출 건수의 합계가 메일에 적힌 총 호출 건수와 맞지 않는다는 점을 보여 준다. 집계 수치가 어디서 어긋났는지 스스로 찾아야 원인 분석의 출발점이 된다. (자료: "합계 | 4748 | 4342 | 406 | 52")
- 회의록에 적힌 키 개수와 발급 대장에 기재된 키가 서로 달라, 키 관리 기록이 실제로 신뢰할 수 있는지 판단해야 한다. (자료: "현재 사용 중인 키는 4개라고 정리했다.")',
    '312 + 587 + 640 + 233 + 705 + 891 + 662 + 430 + 288 = 4748
4748 != 5120
312 + 587 + 640 + 233 + 705 + 891 + 662 + 430 + 288 - 52 = 4696
4748 - 4342 = 406',
    120, 68
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '외부 연동 API 키 유출 정황과 호출 급증 원인 분석 보고서 작성')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '알 수 없는 대역에서 기록된 첫 호출 시각을 로그에서 찾았는가', '09:14:22', NULL, 15),
    ('FIND', '시간대별 표에서 호출 건수가 가장 높았던 값이 얼마인지 찾았는가', '891', NULL, 10),
    ('JUDGE', '시간대별 호출 건수를 합산한 값과 메일에 적힌 총 호출 건수를 나란히 대조해 그 차이를 근거로 설명했는가', NULL, '["시간대별 표의 합산 값과 메일의 총 호출 건수를 각각 숫자로 적었다", "두 수치가 같지 않음을 지적하고 어느 쪽을 신뢰할지 판단했다"]', 20),
    ('JUDGE', '키 발급 대장과 회의록의 키 개수·유효기간 기록을 비교해 키 관리 체계의 허점을 지적했는가', NULL, '["발급 대장에 기재된 키 목록과 회의록에 적힌 키 개수를 나란히 비교했다", "키 유효기간 90일 규칙이 실제 발급 기록에 적용되지 않은 지점을 짚었다"]', 20),
    ('JUDGE', '유출 경로를 복수의 가설로 나누고 각 가설을 뒷받침하는 자료의 수치를 인용했는가', NULL, '["외부 유출, 내부 위조, 키 재사용 등 복수의 가설을 제시했다", "각 가설에 자료의 수치나 기록을 근거로 인용했다"]', 20),
    ('JUDGE', '오늘 취할 조치를 우선순위로 나열하고 각 조치의 근거 자료를 명시했는가', NULL, '["조치에 우선순위를 부여하고 그 순서를 설명했다", "키 순환 주정과 담당자 알림 시점을 다시 설계한 안을 제시했다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '고객 첨부파일 저장 버킷의 공개 읽기 설정 변경 경위 분석',
    '■ 상황
직원 62명이 일하는 온라인 견적 요청 관리 솔루션 회사입니다. 고객사가 계약서와 도면을 올리는 저장 버킷에 어제 오후부터 외부에서 파일을 내려받는 요청이 늘고, 일부 파일 주소가 검색에 노출되었습니다. 보안팀이 경위를 파악하려고 아래 자료를 모았습니다.

■ 자료 1. 버킷 접근 로그
[object-storage access log 2026-05-18]
2026-05-18 13:41:07 GET /uploads/contract/2026/A-1035.pdf 200 anon=off ip=203.217.4.22
2026-05-18 13:41:52 GET /uploads/contract/2026/A-1035.pdf 200 anon=off ip=203.217.4.22
2026-05-18 13:52:19 GET /uploads/quote/2026/B-2214.xlsx 200 anon=off ip=58.123.90.7
2026-05-18 14:03:36 GET /uploads/quote/2026/B-2214.xlsx 200 anon=off ip=58.123.90.7
2026-05-18 14:20:11 PUT /uploads/contract/2026/A-1035.pdf 200 auth=svc-backup ip=10.21.7.44
2026-05-18 14:31:58 GET /uploads/quote/2026/B-2214.xlsx 403 anon=on ip=58.123.90.7

■ 자료 2. 버킷 정책 변경 이력
[object-storage change history]
2026-05-18 13:30:02 policy.update bucket=partner-files principal="*" effect=allow action=s3:GetObject by=김*현(운영)
2026-05-18 13:30:02 acl.update bucket=partner-files public-read -> public-read-write by=김*현(운영)
2026-05-18 14:35:40 policy.update bucket=partner-files principal="*" effect=deny action=s3:GetObject by=김*현(운영)
2026-05-18 14:35:40 acl.update bucket=partner-files public-read-write -> private by=김*현(운영)

■ 자료 3. 보안팀 메일
보낸 사람: 보안팀 정*유
받는 사람: 운영팀, 개발팀
제목: partner-files 버킷 접근 이상 사항 공유 (5월 18일)

안녕하세요, 보안팀입니다.
어제 오후 partner-files 버킷에 외부 주소에서 온 요청이 1,240건 집계되었습니다.
동일 시간대 사내망에서 온 요청은 312건이었습니다.
차단 규칙을 적용한 뒤 5월 19일 외부 요청은 87건까지 줄었습니다.
접속 주소와 파일 경로 대조 결과를 오늘 중으로 정리해 주세요.

■ 자료 4. 운영팀 회의록
일시: 2026-05-19 09:30
참석: 운영팀 4명, 개발팀 2명

- 어제 오후 버킷 정책 변경은 신규 고객사 온보딩 작업의 일부였습니다.
- 파일 주소를 외부에 공유하지 않는다는 내용은 안내문에 없었습니다.
- 차단 규칙 적용 후 남은 요청은 Partner API 재시도 요청으로 보입니다.
- 다음 주에 전체 버킷 목록을 다시 점검하기로 했습니다.',
    '자료를 검토해 외부에서 파일이 내려받은 경위와 현재 노출 상태를 정리하고, 오늘 할 조치와 재발 방지 계획을 우선순위를 붙여 운영팀 보고용 A4 1쪽 보고서로 제출하세요.',
    '- 정책 변경과 함께 접근 권한이 broader로 바뀌었다는 기록으로, 노출 경위를 설명하는 핵심 근거다. (자료: "acl.update bucket=partner-files public-read -> public-read-write")
- 차단 규칙 적용 이후에도 같은 외부 주소에서 요청이 시도되었다는 뜻으로, 조치 후에도 남은 접근이 있음을 보여준다. (자료: "2026-05-18 14:31:58 GET /uploads/quote/2026/B-2214.xlsx 403 anon=on ip=58.123.90.7")',
    '1,240 + 312 = 1,552
1,240 - 87 != 312',
    120, 65
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '고객 첨부파일 저장 버킷의 공개 읽기 설정 변경 경위 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '메일에 적힌 차단 규칙 적용 후 남은 외부 요청 건수를 찾았는가', '87', NULL, 20),
    ('FIND', '정책 변경 기록에서 접근 권한이 바뀐 시각을 찾았는가', '13:30:02', NULL, 20),
    ('JUDGE', '외부 요청이 늘어난 경위를 자료 근거로 설명했는가', NULL, '["정책 변경 시각과 외부 요청 증가 시점을 대조해 쓴다", "외부 요청 1,240건과 사내망 요청 312건을 함께 인용한다", "권한이 공개 상태로 바뀌었던 구간을 지목한다"]', 25),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["공개 권한을 다시 닫는 조치를 먼저 제시한다", "이미 외부에 알려진 파일 주소를 어떻게 처리할지 적는다"]', 20),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["전체 버킷의 공개 여부를 다시 점검하는 범위를 적는다", "정책 변경 이력을 누가 확인하는지 정한다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '스포핑 메일 증가 원인 분석과 발신 도메인 보호 조치 계획',
    '■ 상황
직원 62명이 일하는 스마트 홈 제어기 제작사입니다. 자사 도메인으로 보낸 메일이 일부 수신자 메일함에서 스팸으로 분류되고, 외부 기관을 사칭한 피싱 메일이 자사 도메인 주소로 위조되어 고객 메일로 전달되는 사례가 이번 달 12건 접수되었습니다. 정보보호팀이 원인을 파악하려고 아래 자료를 모았습니다.

■ 자료 1. 스팸 메일함 수신자 신고 목록
[수신자별 스팸 처리 결과, 정보보호팀 수집]

발신인 | 수신 시간 | 제목 | 스팸 처리 여부
k***@smarttechdomain.co.kr | 2026-10-08 오전 9:31 | [알림] 주문번호 변경 안내 | 예
support@smarttechdomain.co.kr | 2026-10-08 오전 10:02 | [알림] 주문번호 변경 안내 | 예
k***@smarttechdomain.co.kr | 2026-10-08 오전 11:17 | [알림] 주문번호 변경 안내 | 아니요 (받은편지함)
no-reply@smarttechdomain.co.kr | 2026-10-09 오후 1:47 | [알림] 주문번호 변경 안내 | 예

■ 자료 2. 메일 게이트웨이 일일 리포트
[2026년 10월 1주 메일 게이트웨이 일일 리포트, 정보보호팀]

구분 | 수
수신된 메일 | 1,286건
스팸으로 분류됨 | 312건
차단됨 | 297건
일반 메일함으로 배달됨 | 15건
발신지 위조(spoofing) 의심 | 43건

■ 자료 3. 메일 서버 DNS 설정 파일
# mail-gateway/dns-records.txt (2026-10-05 조회본)
smarttechdomain.co.kr.
  v=spf1 include:_spf.google.com ~all
  txt "v=DKIM1; k=rsa; p=MIGeCQYJKoZIhvcNAQIBAAKBgQdq923011" (selector: selector1)
  txt "v=DKIM1; k=rsa; p=MIGeCQYJKoZIhvcNAQIBAAKBgQdq923011" (selector: selector2)
  txt "v=DMARC1; p=none; sp=none; pct=100"',
    '자료를 검토해 스팸 메일함에서 걸러지지 않은 원인을 정리하고, 오늘 할 조치와 재발을 막는 방법을 우선순위와 함께 정보보호팀 보고서로 제출하세요.',
    '- 동일한 제목의 메일이 일부는 스팸 처리되지 않고 일반 메일함에 배달되었음을 보여, 차단 규칙이 모든 발신주소에 일괄 적용되지 않음을 알 수 있다. (자료: "아니요 (받은편지함)")
- DMARC 정책이 none으로 설정되어 있어 위조 발신지 메일에 대한 조치(거부 또는 격리)가 적용되지 않는다는 점을 보여, 설정상의 허점이 원인 중 하나이다. (자료: "txt "v=DMARC1; p=none; sp=none; pct=100"")',
    '297 + 15 = 312
43 > 15',
    120, 60
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '스포핑 메일 증가 원인 분석과 발신 도메인 보호 조치 계획')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '스팸 메일함에서 걸러지지 않은 메일의 수치를 찾았는가', '15', NULL, 25),
    ('JUDGE', '스팸 메일함에서 걸러지지 않은 원인을 자료 근거로 설명했는가', NULL, '["차단되지 않은 15건과 차단된 297건을 함께 인용한다", "DMARC 정책이 none으로 설정되어 있음을 지적한다"]', 35),
    ('JUDGE', '오늘 할 조치와 우선순위를 정했는가', NULL, '["DMARC 정책을 quarantine 또는 reject로 바꾸는 일을 먼저 제시한다", "차단되지 않은 15건에 대해 재발송 또는 회신 확인을 제시한다"]', 20),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["발신지 위조 의심 43건을 추적하는 방법을 적는다", "설정 변경 후 메일 게이트웨이 리포트를 다시 확인할 시점을 적는다"]', 20)
) AS v (item_type, item, expected_value, conditions, max_score);
WITH p AS (
  INSERT INTO tbl_practice_problem
    (field_id, difficulty, title, situation, requirement, intent, formula, estimated_minutes, pass_score)
  SELECT f.field_id, 'ADVANCED', '외부 연동 서비스 계정 토큰 만료 오류 급증 원인 분석',
    '■ 상황
직원 120명이 일하는 이커머스 솔루션 회사로, 외부 파트너사에 주문과 재고 정보를 넘기는 API 게이트웨이를 직접 운영합니다. 지난주 화요일 오전부터 파트너사 연동 화면에서 401 오류가 쏟아진다는 제보가 들어왔고, 같은 날 고객사 담당자에게서도 연동 실패 문의가 34건 접수되었습니다. 게이트웨이 앞단에서 토큰을 발급하는 인증 서버와 파트너사별 서비스 계정 관리 기록을 뒤져봤지만, 어느 쪽에서 만료 주기가 어긋났는지 바로 확인되지는 않습니다. 보안팀과 운영팀이 함께 원인 자료를 모았습니다.

■ 자료 1. 게이트웨이 인증 로그
[api-gateway/auth/access.log 2026-03-10]
2026-03-10 09:12:44 WARN token.validate client=partner_a result=expired code=401 path=/v2/orders
2026-03-10 09:12:47 WARN token.validate client=partner_a result=expired code=401 path=/v2/orders
2026-03-10 09:14:02 INFO token.issued client=partner_a grant_type=client_credentials scope=order.read expires_in=2700
2026-03-10 09:41:58 WARN token.validate client=partner_b result=invalid code=401 path=/v2/inventory
2026-03-10 09:42:10 INFO token.issued client=partner_b grant_type=client_credentials scope=inventory.read expires_in=2700
2026-03-10 10:05:33 WARN token.validate client=partner_c result=expired code=401 path=/v2/orders
2026-03-10 10:05:41 INFO key

■ 자료 2. 서비스 계정 인벤토리 표
[외부 연동 서비스 계정 인벤토리, 2026-03-09 작성]

파트너사 | 서비스 계정 수 | 토큰 유효 기간(분) | 마지막 갱신일
A상사 | 12 | 60 | 2026-02-11
B물류 | 8 | 30 | 2026-01-28
C유통 | 5 | 90 | 2026-02-14
합계 | 27 | - | -

■ 자료 3. 보안팀 메일
보낸 사람: 보안팀 정하늘
받는 사람: 운영팀, 개발팀
제목: 3월 감사 대비 서비스 계정 점검 결과 공유

안녕하세요, 보안팀입니다.
감사 대비로 외부 연동에 쓰이는 서비스 계정을 전수 점검했습니다.
현재 등록되어 있는 서비스 계정은 25개이며, 파트너사 3곳에 각각 발급되어 있습니다.
계정별 토큰 유효 기간은 각 사의 연동 사양에 맞춰 30분에서 90분까지 다르게 설정되어 있습니다.
만료 예정이 임박한 계정이 있어 이번 주 안에 갱신을 진행해 주세요.

■ 자료 4. OAuth 클라이언트 설정 파일
# auth-server/oauth-client.yml (2026-03-01 배포본)
oauth:
  clients:
    partner_a:
      token-endpoint: /v2/token
      access-token-ttl-minutes: 45
      refresh-token-ttl-days: 30
    partner_b:
      token-endpoint: /v2/token
      access-token-ttl-minutes: 30
      refresh-token-ttl-days: 30
    partner_c:
      token-endpoint: /v2/token
      access-token-ttl-minutes: 90
      refresh-token-ttl-days: 30',
    '자료를 검토해 토큰 만료 오류가 늘어난 원인을 정리하고, 오늘 취할 조치와 재발 방지 계획을 우선순위를 두어 A4 1쪽 보고서로 제출하세요.',
    '- 인벤토리 표의 합계 행 계정 수가 각 행을 더한 값과 달라, 실제 등록 계정 수를 표와 메일 중 어디로 볼지 가려야 합니다. (자료: "합계 | 27")
- 설정 파일의 A상사 토큰 유효 기간이 인벤토리 표에 적힌 60분과 달라, 어느 쪽이 실제 발급 주기인지 확인해야 합니다. (자료: "access-token-ttl-minutes: 45")',
    '12 + 8 + 5 = 25
25 != 27
45 * 60 = 2700',
    120, 65
  FROM tbl_field f
  WHERE f.field_name = '보안'
    AND NOT EXISTS (SELECT 1 FROM tbl_practice_problem e
                    WHERE e.field_id = f.field_id AND e.difficulty = 'ADVANCED' AND e.title = '외부 연동 서비스 계정 토큰 만료 오류 급증 원인 분석')
  RETURNING practice_problem_id
)
INSERT INTO tbl_practice_criteria (practice_problem_id, item_type, item, expected_value, conditions, max_score)
SELECT p.practice_problem_id, v.item_type, v.item, v.expected_value, v.conditions::jsonb, v.max_score
FROM p CROSS JOIN (VALUES
    ('FIND', '서비스 계정 인벤토리 표의 합계 행에 적힌 서비스 계정 수를 확인했는가', '27', NULL, 20),
    ('FIND', 'OAuth 클라이언트 설정 파일에 적힌 A상사 토큰 유효 기간 값을 확인했는가', '45', NULL, 20),
    ('JUDGE', '토큰 만료 오류의 원인을 자료 근거로 설명했는가', NULL, '["설정 파일의 토큰 유효 기간과 인벤토리 표에 적힌 기간이 다름을 지적한다", "로그의 발급 응답과 인벤토리 기록을 함께 인용해 근거로 든다", "표와 메일의 계정 수 값이 다름을 지적한다"]', 25),
    ('JUDGE', '오늘 취할 조치와 우선순위를 정했는가', NULL, '["계정 수를 어느 자료 기준으로 셀지 정한다", "만료 예정 계정을 어떻게 갱신할지 적는다"]', 20),
    ('JUDGE', '재발을 막을 확인 방법을 제시했는가', NULL, '["설정 파일과 인벤토리 기록의 기간을 대조하는 방법을 적는다", "갱신 이후 오류가 줄었는지 확인할 시점을 적는다"]', 15)
) AS v (item_type, item, expected_value, conditions, max_score);

COMMIT;
