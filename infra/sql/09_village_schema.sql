-- 개발자 마을(GAME). 01_auth_schema.sql, 03_practice_schema.sql을 먼저 실행한다.
BEGIN;

CREATE TABLE tbl_item (
    item_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tab          VARCHAR(20)  NOT NULL
                 CHECK (tab IN ('BUILDING', 'SHOP', 'NATURE', 'PROP', 'ROAD', 'LANDMARK')),
    name         VARCHAR(50)  NOT NULL UNIQUE,
    description  VARCHAR(200) NOT NULL,
    price        INTEGER      NOT NULL CHECK (price > 0),
    model_name   VARCHAR(50)  NOT NULL UNIQUE
);

COMMENT ON TABLE tbl_item IS '개발자 마을 상점에서 파는 아이템';
COMMENT ON COLUMN tbl_item.tab IS '상점 탭. BUILDING 건물, SHOP 가게, NATURE 자연, PROP 소품, ROAD 길, LANDMARK 명소';
COMMENT ON COLUMN tbl_item.price IS '살 때 쓰는 포인트. 구매할 때 서버가 이 값을 쓴다';
COMMENT ON COLUMN tbl_item.model_name IS '화면이 그릴 3D 모델 이름. 화면의 모델 파일 이름과 같다';

-- 마을은 회원마다 하나다. 레벨과 칭호, 땅 크기는 포인트로 계산하므로 저장하지 않는다
CREATE TABLE tbl_village (
    village_id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      BIGINT    NOT NULL UNIQUE REFERENCES tbl_user (user_id),
    total_point  INTEGER   NOT NULL DEFAULT 0 CHECK (total_point >= 0),
    balance      INTEGER   NOT NULL DEFAULT 0 CHECK (balance BETWEEN 0 AND total_point),
    version      INTEGER   NOT NULL DEFAULT 0,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE tbl_village IS '개인회원의 개발자 마을';
COMMENT ON COLUMN tbl_village.total_point IS '지금까지 받은 포인트의 합. 써도 줄지 않는다';
COMMENT ON COLUMN tbl_village.balance IS '아직 쓰지 않은 포인트';
COMMENT ON COLUMN tbl_village.version IS '구매하거나 배치를 저장할 때마다 1씩 커진다. 화면이 옛 마을을 보고 저장하는 것을 막는다';

CREATE TABLE tbl_village_item (
    village_item_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    village_id       BIGINT    NOT NULL REFERENCES tbl_village (village_id),
    item_id          BIGINT    NOT NULL REFERENCES tbl_item (item_id),
    x                INTEGER   CHECK (x BETWEEN 0 AND 13),
    y                INTEGER   CHECK (y BETWEEN 0 AND 13),
    direction        INTEGER   NOT NULL DEFAULT 0 CHECK (direction BETWEEN 0 AND 3),
    price_paid       INTEGER   NOT NULL CHECK (price_paid > 0),
    purchased_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK ((x IS NULL) = (y IS NULL)),
    -- 두 아이템의 자리를 서로 바꿀 때 중간에 잠깐 겹치므로, 겹침은 저장이 모두 끝날 때 검사한다
    UNIQUE (village_id, x, y) DEFERRABLE INITIALLY DEFERRED
);

COMMENT ON TABLE tbl_village_item IS '회원이 산 아이템과 마을에서의 자리';
COMMENT ON COLUMN tbl_village_item.x IS '칸 위치. 보관함에 있으면 x, y 모두 NULL';
COMMENT ON COLUMN tbl_village_item.direction IS '바라보는 방향. 0~3, 1이 커질 때마다 90도 돈다';
COMMENT ON COLUMN tbl_village_item.price_paid IS '살 때 낸 포인트. 나중에 가격이 바뀌어도 그대로 둔다';

CREATE TABLE tbl_point_history (
    point_history_id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id              BIGINT    NOT NULL REFERENCES tbl_user (user_id),
    practice_problem_id  BIGINT    NOT NULL REFERENCES tbl_practice_problem (practice_problem_id),
    point                INTEGER   NOT NULL CHECK (point > 0),
    created_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, practice_problem_id)
);

COMMENT ON TABLE tbl_point_history IS '연습 문제를 통과해 받은 포인트. 같은 문제로는 한 번만 받는다. 쓴 포인트는 tbl_village_item에 있다';

-- 탭 안에서 넣은 순서대로 보인다
INSERT INTO tbl_item (tab, name, description, price, model_name) VALUES
    ('BUILDING', '유리 사옥', '통유리로 지은 깔끔한 회사', 30, 'glass-office'),
    ('BUILDING', '벽돌 로프트', '아치 창과 옥상 물탱크', 60, 'brick-loft'),
    ('BUILDING', '하늘 정원 타워', '층마다 정원, 꼭대기엔 벚나무', 100, 'sky-garden'),
    ('BUILDING', '모던 주택', '네모난 덩어리를 쌓은 집', 30, 'modern-house'),
    ('BUILDING', '빨간 지붕 집', '굴뚝과 꽃 화분, 흰 울타리', 50, 'cottage'),
    ('BUILDING', '지중해 저택', '파란 돔과 수영장', 90, 'villa'),
    ('BUILDING', '데이터센터', '유리 너머로 서버가 보여요', 30, 'data-center'),
    ('BUILDING', '유리 돔 연구소', '삼각 유리로 만든 돔', 60, 'dome-lab'),
    ('BUILDING', 'AI 코어 타워', '빛나는 고리가 천천히 돌아요', 110, 'core-tower'),
    ('BUILDING', '별빛 수호탑', '꼭대기에서 수정이 빛나요', 70, 'star-beacon'),
    ('SHOP', '카페', '지붕 위 커피잔과 야외 자리', 25, 'cafe'),
    ('SHOP', '빵집', '커다란 크루아상 간판', 20, 'bakery'),
    ('SHOP', '서점', '책을 엎어 놓은 모양의 지붕', 25, 'bookshop'),
    ('SHOP', '꽃집', '유리 온실과 꽃 화분', 20, 'florist'),
    ('SHOP', '아이스크림 가게', '레벨만큼 아이스크림이 쌓여요', 15, 'ice-cream-shop'),
    ('NATURE', '벚나무', '분홍 벚나무와 벤치', 5, 'cherry-tree'),
    ('NATURE', '나무와 벤치', '초록 나무 두 그루와 벤치', 5, 'tree-bench'),
    ('NATURE', '소나무 숲', '키가 다른 소나무 세 그루', 5, 'pine-grove'),
    ('NATURE', '호수', '이어 놓으면 넓어져요', 10, 'lake'),
    ('NATURE', '분수 호수', '물줄기가 솟는 3단 분수', 25, 'fountain-lake'),
    ('NATURE', '정자 섬', '연못 가운데 작은 정자', 45, 'pavilion-island'),
    ('NATURE', '호수 오리', '선글라스를 쓴 커다란 오리가 헤엄쳐요', 500, 'duck-lake'),
    ('NATURE', '호수 배', '돛단배가 물결에 흔들려요', 20, 'boat-lake'),
    ('NATURE', '호수 나루터', '물가에 붙는 나무 선착장', 15, 'dock-lake'),
    ('PROP', '튤립 꽃밭', '다섯 가지 색 튤립', 8, 'tulip-garden'),
    ('PROP', '파라솔 쉼터', '파라솔 세 개와 테이블', 10, 'parasol-rest'),
    ('PROP', '벤치 쉼터', '벚나무를 둘러싼 벤치', 10, 'bench-rest'),
    ('PROP', '텃밭', '당근, 토마토, 호박과 허수아비', 10, 'vegetable-garden'),
    ('PROP', '놀이터', '미끄럼틀과 시소, 모래밭', 20, 'playground'),
    ('PROP', '오리 동상', '헤드폰을 쓴 황금 오리', 777, 'duck-statue'),
    ('PROP', '주차장', '길 앞에 놓으면 차 네 대가 드나들어요', 15, 'parking-lot'),
    ('ROAD', '도로', '이어 놓으면 길이 돼요', 10, 'road'),
    ('ROAD', '벚꽃길', '길 양쪽에 벚나무', 20, 'blossom-road'),
    ('ROAD', '별빛 거리', '밤에 전구가 켜져요', 35, 'star-road'),
    ('LANDMARK', '시계탑 광장', '네 면 시계와 종, 뾰족지붕', 150, 'clock-tower'),
    ('LANDMARK', '대관람차', '색색의 칸이 천천히 돌아요', 140, 'ferris-wheel'),
    ('LANDMARK', '로켓 발사대', '하얀 로켓과 주황 정비탑', 160, 'rocket-pad'),
    ('LANDMARK', '동화 성', '고깔 지붕 탑이 모인 성', 120, 'castle'),
    ('LANDMARK', '풍차 섬', '날개가 도는 풍차와 튤립', 80, 'windmill-island'),
    ('LANDMARK', '열기구 거리', '길 위에 떠 있는 열기구', 70, 'balloon-street');

COMMIT;
