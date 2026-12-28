-- =====================================================================
-- 사건의 뮤즈어 아이콘 (2026-12-29, PLAN.md 6-8 — 열세 시 2부)
-- - mystery_case.icons : 이 사건에서 더 쓰는 뮤즈어 그림 JSON [{id, svg}] (svg = 허용한 도형 요소만, 64×64 · 선화).
--   저장소의 /img/muse-icons.svg 에 없는 그림(2부의 고양이처럼 1부 반전이라 공개 저장소에 둘 수 없는 것)을 DB 에 둔다.
--   그림 위에 뮤즈어를 겹칠 때(mystery_image.overlays 의 MUSE) 여기 있으면 이것, 없으면 저장소 그림을 쓴다
-- =====================================================================

ALTER TABLE mystery_case
    ADD COLUMN icons TEXT NULL AFTER hidden_question;
