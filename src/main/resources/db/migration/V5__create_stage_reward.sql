-- =====================================================================
-- 스키마 5: 방 보상 (1부 작업 명세 1-1, 2026-12-01)
-- - 방을 깨면 보관함에 물품이 들어간다. 1·3·5단계 = 바늘 카드, 2·4·6단계 = 그 방의 문제 그림(1번 이미지)
-- - 회원별 보관함은 따로 저장하지 않는다: "탈출한 방의 보상"을 stage_progress(ESCAPED)로 계산한다
-- - 보상 내용(어떤 바늘, 그림 속 시각)은 7단계 풀이의 재료라서 시드에 넣지 않고 관리자 API 로 넣는다
-- =====================================================================

CREATE TABLE stage_reward (
    stage_id   BIGINT      NOT NULL PRIMARY KEY,   -- 방마다 보상은 하나
    kind       VARCHAR(10) NOT NULL,               -- CARD 바늘 카드 / PICTURE 문제 그림
    name       VARCHAR(30) NOT NULL,               -- 보관함에 보이는 이름 ('시침', '2단계 그림')
    hand       VARCHAR(10) NULL,                   -- CARD 만: HOUR 시침 / MINUTE 분침 / SECOND 초침
    clock_time TIME        NULL,                   -- PICTURE 만: 그림 속 시계 시각 (예: 12:10:30). 없으면 시계를 그리지 않는다
    CONSTRAINT fk_stage_reward_stage FOREIGN KEY (stage_id) REFERENCES stage (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
