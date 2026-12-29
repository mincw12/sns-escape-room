-- =====================================================================
-- 맞대 보기 짝에 단서 없는 반응 (2026-12-29, PLAN.md 6-8 — 플레이 리뷰 반영)
-- - mystery_combination.result_clue_id NULL 허용: 관련 있는 두 단서를 맞대면 새 단서 없이 짧은 추리 문구만 (line)
-- (지목 칸마다 여는 단서는 표를 바꾸지 않는다: 둘째 칸부터 mystery_stage.open_clue_id 가 그 칸을 여는 단서)
-- =====================================================================

ALTER TABLE mystery_combination MODIFY result_clue_id BIGINT NULL;
