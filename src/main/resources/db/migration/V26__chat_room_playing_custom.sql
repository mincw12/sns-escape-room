-- =====================================================================
-- 채팅방 종류 더하기 (2026-12-19, PLAN.md 6-2)
-- - PLAYING : 함께 푸는 방. 머더 미스터리 · 퍼즐 테마에 하나 — 테마를 시작한 사람 누구나.
--             끝낸 사람이 쓴 글은 스포글 → 아직 답을 모르는 사람에게 가려진다
-- - CUSTOM  : 관리자가 만든 방. 이름(name)과 입장 조건(access)을 고른다
--             STARTED = 테마를 시작한 사람, FINISHED = 끝낸 사람, ANYONE = 방탈출 튜토리얼을 깬 누구나
-- - hidden  : 관리자가 숨긴 방 (목록에 없고 들어갈 수 없다. 글은 남는다)
-- 후기 방 · 함께 푸는 방은 테마(부)에 하나씩 — 생성 칸 slot 에 UNIQUE (단계 방 · 관리자 방은 NULL 이라 걸리지 않는다)
-- =====================================================================

ALTER TABLE chat_room
    ADD COLUMN name   VARCHAR(30) NULL AFTER part_no,           -- 관리자 방 이름 (다른 방은 화면이 정한다)
    ADD COLUMN access VARCHAR(10) NULL AFTER name,              -- 관리자 방의 입장 조건
    ADD COLUMN hidden BOOLEAN     NOT NULL DEFAULT FALSE AFTER access;

ALTER TABLE chat_room DROP CHECK ck_chat_room_kind;
-- 테마 FK 가 쓰던 인덱스(uk_chat_room_review)를 지우기 전에 테마 인덱스를 먼저 둔다
ALTER TABLE chat_room ADD INDEX idx_chat_room_theme (theme_id);
ALTER TABLE chat_room DROP INDEX uk_chat_room_review;
ALTER TABLE chat_room DROP COLUMN review_part_no;

ALTER TABLE chat_room
    ADD COLUMN slot INT AS (CASE kind WHEN 'REVIEW' THEN part_no WHEN 'PLAYING' THEN 0 END) STORED,
    ADD CONSTRAINT uk_chat_room_slot UNIQUE (theme_id, slot),
    ADD CONSTRAINT ck_chat_room_kind CHECK (
        (kind = 'STAGE' AND stage_id IS NOT NULL AND name IS NULL AND access IS NULL)
        OR (kind IN ('REVIEW', 'PLAYING') AND stage_id IS NULL AND name IS NULL AND access IS NULL)
        OR (kind = 'CUSTOM' AND stage_id IS NULL AND name IS NOT NULL AND access IN ('STARTED', 'FINISHED', 'ANYONE')));

-- 머더 미스터리 · 퍼즐 테마의 함께 푸는 방
INSERT INTO chat_room (theme_id, kind, stage_id, part_no, created_at)
SELECT theme_id, 'PLAYING', NULL, 1, NOW(6) FROM mystery_case;
INSERT INTO chat_room (theme_id, kind, stage_id, part_no, created_at)
SELECT theme_id, 'PLAYING', NULL, 1, NOW(6) FROM puzzle_set;
