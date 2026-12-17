-- =====================================================================
-- 머더 미스터리 후기 방 (리뷰 P3-01, PLAN.md 6-5)
-- 사건마다 후기 방 하나. 그 사건을 한 번이라도 끝낸 회원만 들어온다 (방탈출 튜토리얼과는 상관없이).
-- 글 · 댓글은 늘 스포(spoiler = TRUE)로 쓰고, 그 사건의 진실 엔딩을 본 사람에게만 바로 보인다 (나머지는 눌러서 보기).
--   전체 게시판 : stage_id IS NULL AND review_part_no IS NULL AND review_case_id IS NULL
--   사건 후기 방 : review_case_id = 사건 id
-- =====================================================================

ALTER TABLE post
    ADD COLUMN review_case_id BIGINT NULL AFTER review_part_no,
    ADD CONSTRAINT fk_post_review_case FOREIGN KEY (review_case_id) REFERENCES mystery_case (id),
    ADD INDEX idx_post_mystery_review_feed (review_case_id, id);
