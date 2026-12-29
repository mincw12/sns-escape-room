-- =====================================================================
-- 사건 그림에 표지 · 인물 그림 (2026-12-29, PLAN.md 6-8 — 열세 시 2부 그림 적용)
-- - reveal COVER  : 사건 표지 (사건 화면 머리 · 방탈출 목록의 그 부 자세히 보기). 처음부터 보인다
-- - reveal AVATAR : 인물 그림 (대화 상대 목록 · 말풍선). clue_key 자리에 인물의 content_key (뮤즈는 'muse')
-- =====================================================================

ALTER TABLE mystery_image DROP CHECK ck_mystery_image_reveal;
ALTER TABLE mystery_image DROP CHECK ck_mystery_image_clue;
ALTER TABLE mystery_image
    ADD CONSTRAINT ck_mystery_image_reveal CHECK (reveal IN ('ALWAYS', 'CLUE', 'ENDING', 'HIDDEN', 'SOLVED', 'COVER', 'AVATAR')),
    ADD CONSTRAINT ck_mystery_image_clue CHECK ((reveal IN ('CLUE', 'AVATAR')) = (clue_key IS NOT NULL));
