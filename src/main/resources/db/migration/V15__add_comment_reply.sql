-- =====================================================================
-- 답글 (2026-12-16): 댓글에 한 단계 답글. parent_id = 답글을 단 댓글 (늘 맨 위 댓글, 답글의 답글은 같은 댓글 아래로)
-- 답글도 댓글과 같은 표 · 같은 규칙 (스포 · 숨김 · 삭제), 댓글 수에 같이 센다
-- 답글은 늘 부모보다 늦게 달려서 id 가 크다 → 오래된 순 목록에서 부모가 먼저 나온다 (화면이 부모 밑에 붙인다)
-- =====================================================================

ALTER TABLE comment
    ADD COLUMN parent_id BIGINT NULL AFTER member_id,
    ADD CONSTRAINT fk_comment_parent FOREIGN KEY (parent_id) REFERENCES comment (id);
