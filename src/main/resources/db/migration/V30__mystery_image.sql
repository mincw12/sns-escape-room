-- =====================================================================
-- 머더 미스터리 사건 그림 (2026-12-29, PLAN.md 6-8 ③ — 열세 시 2부 단서 · 장면 그림, story/2부-이미지.md)
-- - image_key : 관리자가 붙이는 이름 (사건 안에서 하나, 예: G-04). 다시 올리면 행을 새로 만든다 (id 가 바뀌어 캐시가 갱신된다)
-- - reveal    : 언제 보이는지 ALWAYS 처음부터 / CLUE 그 단서를 가지면 / ENDING 진실 엔딩 뒤 / HIDDEN 히든 문제를 연 뒤 / SOLVED 히든을 푼 뒤
-- - clue_key  : CLUE 일 때 단서의 content_key (외래 키 대신 key — 내용을 다시 넣어도 그림이 남는다)
-- - overlays  : 그림 위에 사이트가 겹치는 것 JSON [{kind: TEXT, x, y, text, size} | {kind: HOTSPOT, x, y, w, h}] (0~1 비율).
--               시각 · 이름표 같은 글자는 그림에 그리지 않고 여기로. HOTSPOT 은 누르면 히든 문제를 여는 자리 (ENDING 그림만)
-- 그림은 정답 단서라 내용 JSON 에 넣지 않고 따로 올린다 (방 이미지처럼 DB)
-- =====================================================================

CREATE TABLE mystery_image (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id      BIGINT       NOT NULL,
    image_key    VARCHAR(30)  NOT NULL,
    reveal       VARCHAR(10)  NOT NULL,
    clue_key     VARCHAR(30)  NULL,
    alt          VARCHAR(200) NOT NULL,
    overlays     TEXT         NULL,
    content_type VARCHAR(20)  NOT NULL,
    data         MEDIUMBLOB   NOT NULL,
    created_at   DATETIME(6)  NOT NULL,
    CONSTRAINT uk_mystery_image UNIQUE (case_id, image_key),
    CONSTRAINT fk_mystery_image_case FOREIGN KEY (case_id) REFERENCES mystery_case (id),
    CONSTRAINT ck_mystery_image_reveal CHECK (reveal IN ('ALWAYS', 'CLUE', 'ENDING', 'HIDDEN', 'SOLVED')),
    CONSTRAINT ck_mystery_image_clue CHECK ((reveal = 'CLUE') = (clue_key IS NOT NULL))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
