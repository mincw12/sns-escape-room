-- =====================================================================
-- 열세 시 2부: 방탈출 테마의 부에 머더 미스터리 사건 잇기 (2026-12-29, PLAN.md 6-8 ②)
-- - mystery_case.part_no  : 방탈출 테마의 몇 부인지 (머더 미스터리 테마의 사건은 NULL).
--                           테마 + 부(머더 미스터리 테마는 0)마다 사건 하나 — 생성 칸 part_key 에 UNIQUE
--                           (새 UNIQUE 를 먼저 만들고 옛 UNIQUE(theme_id) 를 지운다 — 테마 외래 키가 쓸 인덱스)
-- - chat_room.slot        : 함께 푸는 방도 부마다 하나가 되게 -part_no 로 (후기 방 = part_no 그대로).
--                           이미 있는 함께 푸는 방(머더 미스터리 · 퍼즐 테마, part_no = 1)은 -1 이 된다
-- - content_version.target: 부에 붙은 사건은 사건 id 로 넣는다 (CASE)
-- =====================================================================

ALTER TABLE mystery_case
    ADD COLUMN part_no  INT NULL AFTER theme_id,
    ADD COLUMN part_key INT AS (IFNULL(part_no, 0)) STORED AFTER part_no,
    ADD CONSTRAINT uk_mystery_case_part UNIQUE (theme_id, part_key),
    ADD CONSTRAINT ck_mystery_case_part CHECK (part_no IS NULL OR part_no >= 1);
ALTER TABLE mystery_case DROP INDEX uk_mystery_case_theme;

ALTER TABLE chat_room DROP INDEX uk_chat_room_slot;
ALTER TABLE chat_room
    MODIFY COLUMN slot INT AS (CASE kind WHEN 'REVIEW' THEN part_no WHEN 'PLAYING' THEN -part_no END) STORED;
ALTER TABLE chat_room ADD CONSTRAINT uk_chat_room_slot UNIQUE (theme_id, slot);

ALTER TABLE content_version DROP CHECK ck_content_version_target;
ALTER TABLE content_version
    ADD CONSTRAINT ck_content_version_target CHECK (target IN ('STAGE', 'MYSTERY', 'PUZZLE', 'CASE'));
