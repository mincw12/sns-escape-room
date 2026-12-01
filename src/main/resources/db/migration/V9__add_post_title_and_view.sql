-- =====================================================================
-- 전체 게시판을 글 게시판 형식으로 (목록: 제목 [댓글 수] · 작성자 · 작성일 · 조회수, 글을 누르면 상세 화면) — 2026-12-02
-- - post.title : 전체 게시판 글만 쓴다 (필수, 서비스에서 확인). 1부 채팅방 글은 지금처럼 본문만이라 NULL
-- - post_view  : 조회 기록. 한 사람이 한 글을 여러 번 열어도 한 번만 센다 (UNIQUE). 작성자 본인이 연 것은 남기지 않는다
--                조회수는 좋아요 수처럼 저장하지 않고 이 표의 행 수로 계산한다
-- =====================================================================

ALTER TABLE post ADD COLUMN title VARCHAR(50) NULL AFTER member_id;

-- 이미 있던 전체 게시판 글: 본문 첫 줄 앞 30자를 제목으로
UPDATE post
SET title = LEFT(SUBSTRING_INDEX(content, '\n', 1), 30)
WHERE stage_id IS NULL AND review_part_no IS NULL;

CREATE TABLE post_view (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    post_id    BIGINT      NOT NULL,
    member_id  BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_post_view UNIQUE (post_id, member_id),
    CONSTRAINT fk_post_view_post   FOREIGN KEY (post_id)   REFERENCES post (id),
    CONSTRAINT fk_post_view_member FOREIGN KEY (member_id) REFERENCES member (id),
    INDEX idx_post_view_member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
