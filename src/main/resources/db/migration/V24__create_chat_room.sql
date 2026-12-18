-- =====================================================================
-- 채팅방 테이블 (2026-12-19, PLAN.md 6-2). 테마가 늘어나도 글 테이블은 그대로 두고 방 행만 더한다.
-- - chat_room : 테마의 채팅방 하나
--     STAGE  = 방탈출 단계 방 (stage_id, 튜토리얼 제외). part_no = 그 단계의 부
--     REVIEW = 테마 후기 방. 방탈출은 부마다 하나 (part_no), 머더 미스터리 · 퍼즐은 테마에 하나 (part_no = 1)
--   누가 들어가는지 · 무엇을 가리는지는 테마 종류(theme.kind)로 서버가 정한다 (ChatRoomPolicy)
--   방은 내용을 만들 때 생긴다: 방탈출 부 · 사건 · 퍼즐 묶음은 관리자 저장 때, 방탈출 단계는 단계를 넣는 마이그레이션에서
-- - post.room_id : 채팅방 글 (NULL = 전체 게시판). 옛 stage_id · review_part_no · review_case_id 를 옮기고 지운다
-- =====================================================================

CREATE TABLE chat_room (
    id             BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    theme_id       BIGINT      NOT NULL,
    kind           VARCHAR(10) NOT NULL,             -- STAGE / REVIEW
    stage_id       BIGINT      NULL,                 -- STAGE 방의 단계
    part_no        INT         NOT NULL,             -- 부 번호 (머더 미스터리 · 퍼즐은 1)
    -- 후기 방은 (테마, 부)마다 하나. 단계 방은 NULL 이라 이 UNIQUE 에 걸리지 않는다
    review_part_no INT AS (CASE WHEN kind = 'REVIEW' THEN part_no END) STORED,
    created_at     DATETIME(6) NOT NULL,
    CONSTRAINT uk_chat_room_stage UNIQUE (stage_id),
    CONSTRAINT uk_chat_room_review UNIQUE (theme_id, review_part_no),
    CONSTRAINT fk_chat_room_theme FOREIGN KEY (theme_id) REFERENCES theme (id),
    CONSTRAINT fk_chat_room_stage FOREIGN KEY (stage_id) REFERENCES stage (id),
    CONSTRAINT ck_chat_room_kind CHECK ((kind = 'STAGE' AND stage_id IS NOT NULL)
                                     OR (kind = 'REVIEW' AND stage_id IS NULL)),
    CONSTRAINT ck_chat_room_part CHECK (part_no >= 1)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 방탈출 단계 방: 튜토리얼을 뺀 단계마다 (부 번호로 방탈출 테마의 부와 잇는다)
INSERT INTO chat_room (theme_id, kind, stage_id, part_no, created_at)
SELECT tp.theme_id, 'STAGE', s.id, s.part_no, NOW(6)
FROM stage s
JOIN theme_part tp ON tp.part_no = s.part_no
JOIN theme t ON t.id = tp.theme_id AND t.kind = 'ESCAPE'
WHERE s.stage_type <> 'TUTORIAL'
ORDER BY s.part_no, s.stage_no;

-- 방탈출 후기 방: 부마다
INSERT INTO chat_room (theme_id, kind, stage_id, part_no, created_at)
SELECT tp.theme_id, 'REVIEW', NULL, tp.part_no, NOW(6)
FROM theme_part tp
JOIN theme t ON t.id = tp.theme_id AND t.kind = 'ESCAPE'
ORDER BY tp.theme_id, tp.part_no;

-- 머더 미스터리 · 퍼즐 후기 방: 테마에 하나
INSERT INTO chat_room (theme_id, kind, stage_id, part_no, created_at)
SELECT theme_id, 'REVIEW', NULL, 1, NOW(6) FROM mystery_case;
INSERT INTO chat_room (theme_id, kind, stage_id, part_no, created_at)
SELECT theme_id, 'REVIEW', NULL, 1, NOW(6) FROM puzzle_set;

-- ---------- 글: room_id 로 옮긴다 ----------
ALTER TABLE post
    ADD COLUMN room_id BIGINT NULL AFTER id,
    ADD CONSTRAINT fk_post_room FOREIGN KEY (room_id) REFERENCES chat_room (id),
    -- 피드: WHERE room_id = ? (전체 게시판: IS NULL) AND id < :cursor ORDER BY id DESC
    ADD INDEX idx_post_room_feed (room_id, id),
    ADD INDEX idx_post_member (member_id, id);

UPDATE post p
JOIN chat_room r ON r.stage_id = p.stage_id
SET p.room_id = r.id
WHERE p.stage_id IS NOT NULL;

UPDATE post p
JOIN chat_room r ON r.kind = 'REVIEW' AND r.part_no = p.review_part_no
JOIN theme t ON t.id = r.theme_id AND t.kind = 'ESCAPE'
SET p.room_id = r.id
WHERE p.review_part_no IS NOT NULL;

UPDATE post p
JOIN mystery_case c ON c.id = p.review_case_id
JOIN chat_room r ON r.kind = 'REVIEW' AND r.theme_id = c.theme_id
SET p.room_id = r.id
WHERE p.review_case_id IS NOT NULL;

ALTER TABLE post
    DROP FOREIGN KEY fk_post_progress,
    DROP FOREIGN KEY fk_post_stage,
    DROP FOREIGN KEY fk_post_review_case;

ALTER TABLE post DROP CHECK ck_post_board;

ALTER TABLE post
    DROP INDEX idx_post_feed,
    DROP INDEX idx_post_review_feed,
    DROP INDEX idx_post_member_stage,
    DROP INDEX idx_post_mystery_review_feed,
    DROP COLUMN stage_id,
    DROP COLUMN review_part_no,
    DROP COLUMN review_case_id;
