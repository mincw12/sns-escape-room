-- =====================================================================
-- 콘텐츠 관리 정리 (2026-12-19, PLAN.md 6-7)
-- - theme.hidden    : 관리자가 숨긴 테마. 방탈출 목록 · 채팅방에서 빠지고 플레이 · 입장이 막힌다 (관리자 · 테스트 계정은 보인다)
-- - theme_cover     : 테마 표지 그림 (테마에 하나, 방 이미지처럼 DB 에)
-- - content_version : 콘텐츠를 넣을 때마다 그 JSON 을 남긴다 (목록 · 되돌리기). target = STAGE(단계 id) / MYSTERY · PUZZLE(테마 id)
--                     정답이 들어 있으므로 관리자 API 로만 읽는다
-- - 머더 미스터리 행에 content_key : 내용을 다시 넣어도 같은 key 의 행을 고쳐서 판 기록을 살린다.
--   이미 있던 행은 순번으로 key 를 채운다 (npc1 · clue1 · q1 · opt{단계}_{순번}). 순서(seq)는 key 와 달리 바뀔 수 있어 UNIQUE 를 key 로 옮긴다
-- =====================================================================

ALTER TABLE theme ADD COLUMN hidden BOOLEAN NOT NULL DEFAULT FALSE AFTER featured;

CREATE TABLE theme_cover (
    theme_id     BIGINT      NOT NULL PRIMARY KEY,
    content_type VARCHAR(20) NOT NULL,
    data         MEDIUMBLOB  NOT NULL,
    updated_at   DATETIME(6) NOT NULL,
    CONSTRAINT fk_theme_cover_theme FOREIGN KEY (theme_id) REFERENCES theme (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE content_version (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    theme_id   BIGINT      NOT NULL,
    target     VARCHAR(10) NOT NULL,
    target_id  BIGINT      NOT NULL,
    content    LONGTEXT    NOT NULL,
    admin_id   BIGINT      NOT NULL,
    note       VARCHAR(30) NOT NULL,             -- 넣기 · 되돌리기 (#n) · 처음 기록
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_content_version_theme FOREIGN KEY (theme_id) REFERENCES theme (id),
    CONSTRAINT fk_content_version_admin FOREIGN KEY (admin_id) REFERENCES member (id),
    CONSTRAINT ck_content_version_target CHECK (target IN ('STAGE', 'MYSTERY', 'PUZZLE')),
    INDEX idx_content_version_target (target, target_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

ALTER TABLE mystery_npc ADD COLUMN content_key VARCHAR(30) NULL AFTER seq;
UPDATE mystery_npc SET content_key = CONCAT('npc', seq);
ALTER TABLE mystery_npc MODIFY content_key VARCHAR(30) NOT NULL,
    ADD CONSTRAINT uk_mystery_npc_key UNIQUE (case_id, content_key);
ALTER TABLE mystery_npc DROP INDEX uk_mystery_npc;

ALTER TABLE mystery_clue ADD COLUMN content_key VARCHAR(30) NULL AFTER seq;
UPDATE mystery_clue SET content_key = CONCAT('clue', seq);
ALTER TABLE mystery_clue MODIFY content_key VARCHAR(30) NOT NULL,
    ADD CONSTRAINT uk_mystery_clue_key UNIQUE (case_id, content_key);
ALTER TABLE mystery_clue DROP INDEX uk_mystery_clue;

ALTER TABLE mystery_question ADD COLUMN content_key VARCHAR(30) NULL AFTER seq;
UPDATE mystery_question SET content_key = CONCAT('q', seq);
ALTER TABLE mystery_question MODIFY content_key VARCHAR(30) NOT NULL,
    ADD CONSTRAINT uk_mystery_question_key UNIQUE (case_id, content_key);
ALTER TABLE mystery_question DROP INDEX uk_mystery_question;

ALTER TABLE mystery_option ADD COLUMN content_key VARCHAR(30) NULL AFTER seq;
UPDATE mystery_option o JOIN mystery_stage s ON s.id = o.stage_id SET o.content_key = CONCAT('opt', s.stage_no, '_', o.seq);
ALTER TABLE mystery_option MODIFY content_key VARCHAR(30) NOT NULL,
    ADD CONSTRAINT uk_mystery_option_key UNIQUE (stage_id, content_key);
ALTER TABLE mystery_option DROP INDEX uk_mystery_option;
