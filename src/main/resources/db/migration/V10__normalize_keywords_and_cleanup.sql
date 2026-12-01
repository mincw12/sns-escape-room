-- =====================================================================
-- 정규화 · 정리 (2026-12-02)
-- ① 1정규형: 쉼표로 이어 한 칸에 두던 열쇠 낱말을 낱말 하나 = 행 하나로 나눈다
--    stage_expected_question.keywords → stage_expected_question_keyword
--    stage_dialogue.keywords          → stage_dialogue_keyword
--    seq = 낱말 순서 (0부터, JPA @OrderColumn). 같은 문장에 같은 낱말은 한 번만 (UNIQUE)
--    문장 행이 지워지면 낱말도 같이 지운다 (ON DELETE CASCADE: 관리자 API 는 방 단위로 통째로 지우고 다시 넣는다)
-- ③ 화면에서 더 쓰지 않는 칸을 지운다
--    stage_reward.clock_time · clock_x · clock_y · clock_radius (보관함 그림은 그림 전체 확대로 바뀜, 바늘은 그림에 직접 그림)
--    stage_word.distance (단어는 시계판 바깥 고리 하나에 놓는다)
-- ④ 종류에 따라 비어야 하는 칸을 DB 가 막는다 (CHECK)
--    stage_reward: CARD 면 hand 가 있고, PICTURE 면 hand 가 없다
--    stage_word  : 각도 0 이상 360 미만
-- =====================================================================

-- ---------- ① 열쇠 낱말 ----------

CREATE TABLE stage_expected_question_keyword (
    question_id BIGINT      NOT NULL,
    seq         INT         NOT NULL,              -- 낱말 순서 (0부터)
    keyword     VARCHAR(20) NOT NULL,
    PRIMARY KEY (question_id, seq),
    CONSTRAINT uk_stage_expected_question_keyword UNIQUE (question_id, keyword),
    CONSTRAINT fk_stage_expected_question_keyword FOREIGN KEY (question_id)
        REFERENCES stage_expected_question (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE stage_dialogue_keyword (
    dialogue_id BIGINT      NOT NULL,              -- REPLY 줄만 낱말을 가진다 (서비스에서 확인)
    seq         INT         NOT NULL,
    keyword     VARCHAR(20) NOT NULL,
    PRIMARY KEY (dialogue_id, seq),
    CONSTRAINT uk_stage_dialogue_keyword UNIQUE (dialogue_id, keyword),
    CONSTRAINT fk_stage_dialogue_keyword FOREIGN KEY (dialogue_id)
        REFERENCES stage_dialogue (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 이미 있던 값 옮기기: "숫자,주소" → JSON 배열 ["숫자","주소"] 로 바꿔 JSON_TABLE 로 행을 만든다 (MySQL 8)
-- 관리자 API 가 쉼표·따옴표 없는 20자 이하 낱말만 받아 왔으므로 그대로 옮길 수 있다
INSERT INTO stage_expected_question_keyword (question_id, seq, keyword)
SELECT q.id, k.ord - 1, TRIM(k.keyword)
FROM stage_expected_question q,
     JSON_TABLE(CONCAT('["', REPLACE(REPLACE(q.keywords, '"', ''), ',', '","'), '"]'), '$[*]'
                COLUMNS (ord FOR ORDINALITY, keyword VARCHAR(20) PATH '$')) k
WHERE q.keywords IS NOT NULL AND q.keywords <> '' AND TRIM(k.keyword) <> '';

INSERT INTO stage_dialogue_keyword (dialogue_id, seq, keyword)
SELECT d.id, k.ord - 1, TRIM(k.keyword)
FROM stage_dialogue d,
     JSON_TABLE(CONCAT('["', REPLACE(REPLACE(d.keywords, '"', ''), ',', '","'), '"]'), '$[*]'
                COLUMNS (ord FOR ORDINALITY, keyword VARCHAR(20) PATH '$')) k
WHERE d.keywords IS NOT NULL AND d.keywords <> '' AND TRIM(k.keyword) <> '';

ALTER TABLE stage_expected_question DROP COLUMN keywords;
ALTER TABLE stage_dialogue DROP COLUMN keywords;

-- ---------- ③ 쓰지 않는 칸 ----------

ALTER TABLE stage_reward
    DROP COLUMN clock_time,
    DROP COLUMN clock_x,
    DROP COLUMN clock_y,
    DROP COLUMN clock_radius;

ALTER TABLE stage_word DROP COLUMN distance;

-- ---------- ④ CHECK ----------

ALTER TABLE stage_reward
    ADD CONSTRAINT ck_stage_reward_hand CHECK (
        (kind = 'CARD' AND hand IS NOT NULL) OR (kind = 'PICTURE' AND hand IS NULL));

ALTER TABLE stage_word
    ADD CONSTRAINT ck_stage_word_angle CHECK (angle >= 0 AND angle < 360);
