-- 기존 클리어 기록은 유지한다. 시도 날짜는 서울 기준.
ALTER TABLE puzzle_play
    ADD COLUMN ending_day DATE NULL,
    ADD COLUMN ending_attempts INT NOT NULL DEFAULT 0,
    ADD COLUMN ending_opened_at DATETIME(6) NULL;
