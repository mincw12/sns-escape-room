-- =====================================================================
-- 방탈출 테마 목록 화면 (2026-12-08, escape-theme-list 시안 → 프로젝트에 맞춤)
-- - theme      : 목록에 보이는 테마 (이름 · 장르 · 난이도 · 소개 · 몇 부작). 지금은 '열세 시' 하나
-- - theme_part : 테마의 부마다 이름표와 공개 여부. 방(단계) 자체는 지금처럼 stage 표에 있고, 부 번호(stage.part_no)로 잇는다
--                (단계를 다시 저장하지 않는다 — 몇 단계인지 · 진행은 stage · stage_progress 로 계산)
-- - 부를 여는 조건 (PLAN.md 6-4): released = TRUE 이고 그 부의 방이 있으면 공개. 2부부터는 앞 부를 깬 사람만 들어간다
-- - 테마가 하나라 stage 에는 테마 칸을 두지 않는다. 두 번째 테마를 만들 때 stage.theme_id 를 더한다
-- - 테마 그림(image)은 나중에 (PLAN.md 6-4 메모)
-- 이야기 내용은 넣지 않는다: 2부 · 3부의 이름표와 설명은 비워 두고 관리자가 채운다
-- =====================================================================

CREATE TABLE theme (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    slug          VARCHAR(50)  NOT NULL,             -- 주소용 영문 이름
    title         VARCHAR(100) NOT NULL,
    genre         VARCHAR(50)  NOT NULL,             -- '추리 · 바다거북 스프 · 메타 퍼즐'
    difficulty    TINYINT      NOT NULL,             -- 1~4 (★ 개수)
    description   VARCHAR(300) NOT NULL,             -- 목록에 보이는 소개 (스포일러 없이)
    planned_parts INT          NOT NULL,             -- 몇 부작으로 계획했는지 (아직 없는 부도 '준비 중' 으로 보인다)
    featured      BOOLEAN      NOT NULL DEFAULT FALSE, -- 목록 맨 위 큰 자리 (없으면 display_order 가 가장 작은 테마)
    display_order INT          NOT NULL DEFAULT 0,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_theme_slug UNIQUE (slug),
    CONSTRAINT ck_theme_difficulty CHECK (difficulty BETWEEN 1 AND 4),
    CONSTRAINT ck_theme_planned_parts CHECK (planned_parts >= 1)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE theme_part (
    theme_id    BIGINT       NOT NULL,
    part_no     INT          NOT NULL,               -- stage.part_no 와 같은 번호
    subtitle    VARCHAR(30)  NULL,                   -- 부의 짧은 이름 (공개 전에는 화면에 내려가지 않는다)
    description VARCHAR(300) NULL,                   -- 부 소개 (공개 전에는 화면에 내려가지 않는다)
    released    BOOLEAN      NOT NULL DEFAULT FALSE, -- 관리자가 공개했는지
    PRIMARY KEY (theme_id, part_no),
    CONSTRAINT fk_theme_part_theme FOREIGN KEY (theme_id) REFERENCES theme (id),
    CONSTRAINT ck_theme_part_no CHECK (part_no >= 1)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

INSERT INTO theme (id, slug, title, genre, difficulty, description, planned_parts, featured, display_order, created_at, updated_at)
VALUES (1, 'thirteen-oclock', '열세 시', '추리 · 바다거북 스프 · 메타 퍼즐', 3,
        '시계가 열세 번 울린 밤, 일곱 개의 방이 차례로 열린다. 뮤즈의 안내를 따라 문을 하나씩 열어 보세요.',
        3, TRUE, 1, NOW(6), NOW(6));

INSERT INTO theme_part (theme_id, part_no, subtitle, description, released) VALUES
    (1, 1, '사건', '일곱 개의 방을 차례로 탈출합니다. 방을 깰 때마다 보관함에 단서가 쌓여요.', TRUE),
    (1, 2, NULL, NULL, FALSE),
    (1, 3, NULL, NULL, FALSE);
