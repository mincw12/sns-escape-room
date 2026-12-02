-- =====================================================================
-- 작성자 칭호 (2026-12-03): 얻은 업적 중 하나를 골라 닉네임 옆에 보여 준다
-- - 한 사람에 칭호 하나 (member_id 가 기본키). 칭호를 끄면 행을 지운다
-- - (member_id, achievement) 는 member_achievement 에 있어야 한다 (외래키) → 얻지 않은 업적은 DB 도 막는다
--   업적은 지우지 않으므로 이 외래키가 걸려서 곤란할 일은 없다
-- - 칭호 이름은 저장하지 않는다 (업적 이름은 코드의 Achievement enum 에 있고, 바뀌면 칭호도 같이 바뀐다)
-- =====================================================================

CREATE TABLE member_title (
    member_id   BIGINT      NOT NULL PRIMARY KEY,
    achievement VARCHAR(30) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    CONSTRAINT fk_member_title_achievement FOREIGN KEY (member_id, achievement)
        REFERENCES member_achievement (member_id, achievement)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
