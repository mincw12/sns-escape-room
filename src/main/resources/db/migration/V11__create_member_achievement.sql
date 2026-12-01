-- =====================================================================
-- 업적 (내 정보 화면의 업적 창, 2026-12-02)
-- - 업적의 종류·이름·조건은 코드(Achievement enum)에 있다. 이 표는 "누가 언제 얻었는지" 만
-- - 한 사람이 한 업적은 한 번만 (UNIQUE). 얻는 순간 저장한다 (탈출·글·댓글·좋아요·질문 이벤트)
-- - notified_at = 화면에 토스트로 알린 시각. NULL 이면 아직 안 알렸다 (다음에 화면을 열 때 알린다)
-- - 이미 있던 계정은 지금까지의 기록으로 한 번 채운다. 한꺼번에 토스트가 쏟아지지 않게 알린 것으로 둔다
-- =====================================================================

CREATE TABLE member_achievement (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id   BIGINT      NOT NULL,
    achievement VARCHAR(30) NOT NULL,                -- Achievement enum 이름
    earned_at   DATETIME(6) NOT NULL,
    notified_at DATETIME(6) NULL,
    CONSTRAINT uk_member_achievement UNIQUE (member_id, achievement),
    CONSTRAINT fk_member_achievement_member FOREIGN KEY (member_id) REFERENCES member (id),
    -- 아직 안 알린 업적 찾기: WHERE member_id = ? AND notified_at IS NULL
    INDEX idx_member_achievement_notify (member_id, notified_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------- 이미 있던 기록으로 채우기 ----------

-- 진행: 1부 1단계 · 4단계 · 마지막 단계 탈출 (탈출 시각)
INSERT INTO member_achievement (member_id, achievement, earned_at, notified_at)
SELECT sp.member_id, a.code, sp.escaped_at, NOW(6)
FROM stage_progress sp
JOIN stage s ON s.id = sp.stage_id AND s.part_no = 1
JOIN (SELECT 'FIRST_STEP' AS code, 1 AS stage_no
      UNION ALL SELECT 'HALFWAY', 4
      UNION ALL SELECT 'PART1_CLEAR', (SELECT MAX(stage_no) FROM stage WHERE part_no = 1)) a ON a.stage_no = s.stage_no
WHERE sp.status = 'ESCAPED';

-- 숨은: 자정 ~ 새벽 4시 사이에 탈출 (가장 이른 그런 탈출 시각)
INSERT INTO member_achievement (member_id, achievement, earned_at, notified_at)
SELECT member_id, 'MIDNIGHT_ESCAPE', MIN(escaped_at), NOW(6)
FROM stage_progress
WHERE status = 'ESCAPED' AND HOUR(escaped_at) < 4
GROUP BY member_id;

-- 소통: 첫 글 · 첫 댓글 (처음 쓴 시각)
INSERT INTO member_achievement (member_id, achievement, earned_at, notified_at)
SELECT member_id, 'FIRST_POST', MIN(created_at), NOW(6) FROM post GROUP BY member_id;

INSERT INTO member_achievement (member_id, achievement, earned_at, notified_at)
SELECT member_id, 'FIRST_COMMENT', MIN(created_at), NOW(6) FROM comment GROUP BY member_id;

-- 소통: 지우지 않은 댓글 10개
INSERT INTO member_achievement (member_id, achievement, earned_at, notified_at)
SELECT member_id, 'COMMENTS_10', NOW(6), NOW(6)
FROM comment WHERE deleted_at IS NULL
GROUP BY member_id HAVING COUNT(*) >= 10;

-- 소통: 남에게 받은 좋아요 10개 (지우지 않은 내 글, 내가 누른 것은 빼고)
INSERT INTO member_achievement (member_id, achievement, earned_at, notified_at)
SELECT p.member_id, 'LIKES_RECEIVED_10', NOW(6), NOW(6)
FROM post_like l JOIN post p ON p.id = l.post_id
WHERE p.deleted_at IS NULL AND l.member_id <> p.member_id
GROUP BY p.member_id HAVING COUNT(*) >= 10;

-- 숨은: 바다거북 스프 질문 100번 (모든 방 합계)
INSERT INTO member_achievement (member_id, achievement, earned_at, notified_at)
SELECT member_id, 'QUESTIONS_100', NOW(6), NOW(6)
FROM turtle_soup_question
GROUP BY member_id HAVING COUNT(*) >= 100;
