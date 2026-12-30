-- =====================================================================
-- 스포 필터 낱말 (2026-12-31, PLAN.md 6-2). 방탈출은 단계 정답(stage_answer)으로 거르지만,
-- 머더 미스터리 사건 · 퍼즐에는 '정답 낱말' 이 없어서 전체 게시판 · 함께 푸는 방 · 관리자 방에서 걸리는 게 없었다.
-- - spoiler_word : 관리자가 내용 JSON 의 spoilerWords 로 고른 낱말 (범인 이름 · 결정적 단서 등)
--     part_no = 사건이 붙은 부 (머더 미스터리 · 퍼즐 테마는 1, 채팅방의 part_no 와 같은 뜻)
--   내용을 넣을 때 (테마, 부)의 낱말을 통째로 바꾼다. 화면에는 내려주지 않는다
-- =====================================================================

CREATE TABLE spoiler_word (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    theme_id   BIGINT      NOT NULL,
    part_no    INT         NOT NULL,
    word       VARCHAR(50) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_spoiler_word_theme FOREIGN KEY (theme_id) REFERENCES theme (id),
    CONSTRAINT ck_spoiler_word_part CHECK (part_no >= 1),
    INDEX idx_spoiler_word_theme_part (theme_id, part_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
