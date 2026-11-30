-- =====================================================================
-- 스키마 8: 7단계 메타 퍼즐 (1부 작업 명세 7, 8장, 2026-12-01)
-- - 보상 그림의 시계 위치: 확대 화면에서 시계를 화면 한가운데에 놓는다 (7단계에서 바늘을 그림 밖으로 이어 단어를 짚는다)
--   clock_x · clock_y = 시계 중심 (그림 너비 · 높이 대비 0~1), clock_radius = 시계 반지름 (그림 너비 대비 0~1)
-- - stage_word: 확대한 그림 둘레에 놓는 단어. 각도(12시 = 0°, 시계방향)와 거리(확대 원 반지름 대비)로 저장해
--   화면 크기가 달라도 바늘 방향과 맞는다. 풀이 재료라서 시드에 넣지 않고 관리자 API 로 넣는다
-- =====================================================================

ALTER TABLE stage_reward
    ADD COLUMN clock_x      DOUBLE NULL,
    ADD COLUMN clock_y      DOUBLE NULL,
    ADD COLUMN clock_radius DOUBLE NULL;

CREATE TABLE stage_word (
    id       BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    stage_id BIGINT      NOT NULL,
    seq      INT         NOT NULL,                 -- 1, 2, 3 ... (그리는 순서일 뿐, 뜻은 없다)
    word     VARCHAR(30) NOT NULL,
    angle    DOUBLE      NOT NULL,                 -- 0 이상 360 미만, 12시 = 0°, 시계방향
    distance DOUBLE      NOT NULL,                 -- 확대 원 반지름 대비 (1.2 = 원 바깥 20%)
    CONSTRAINT uk_stage_word UNIQUE (stage_id, seq),
    CONSTRAINT fk_stage_word_stage FOREIGN KEY (stage_id) REFERENCES stage (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
