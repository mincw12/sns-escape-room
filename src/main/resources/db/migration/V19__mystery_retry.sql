-- =====================================================================
-- 머더 미스터리 재도전 (PLAN.md 6-5, docs 리뷰 P1-02)
-- 증거 부족 엔딩이면 같은 판에서 마지막 추리를 한 번 더 할 수 있다. 첫 결과는 지우지 않고 여기 남긴다.
-- - first_ending_kind : 재도전 전에 받은 엔딩 종류 (지금은 늘 INSUFFICIENT). NULL 이면 재도전하지 않은 판
-- - first_finished_at : 첫 지목을 낸 때
-- 지금 결과(ending_kind · ending_id · finished_at)는 재도전한 뒤의 마지막 지목 결과다
-- =====================================================================

ALTER TABLE play_session
    ADD COLUMN first_ending_kind VARCHAR(20) NULL AFTER finished_at,
    ADD COLUMN first_finished_at DATETIME(6) NULL AFTER first_ending_kind;
