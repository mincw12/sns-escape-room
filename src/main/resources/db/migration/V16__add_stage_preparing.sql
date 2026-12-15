-- =====================================================================
-- 단계 '준비 중' (2026-12-16): 관리자가 방 콘텐츠를 바꾸면 저절로 준비 중이 되고, 방탈출 관리 화면에서 '공개'를 눌러야 풀린다.
-- 준비 중인 방은 목록에 '준비 중'으로 보이고, 그 방에 있는 일반 회원은 문제 · 정답 · 질문 · 대화를 쓸 수 없다
-- (관리자와 테스트 계정은 그대로 풀어 볼 수 있다)
-- - preparing_since: 준비 중이 된 시각 (공개하면 NULL)
-- 콘텐츠를 아직 넣지 않은 방(자리표시 글 그대로)은 처음부터 준비 중으로 둔다
-- =====================================================================

ALTER TABLE stage
    ADD COLUMN preparing       BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN preparing_since DATETIME(6) NULL;

UPDATE stage SET preparing = TRUE, preparing_since = NOW(6) WHERE puzzle = '(퍼즐 준비 중)';
