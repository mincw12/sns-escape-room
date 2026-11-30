-- =====================================================================
-- 스키마 6: 빈칸 정답 (1부 작업 명세 1-4, 3장, 2026-12-01)
-- - 바다거북 스프 정답은 빈칸 문장. 화면에 빈칸 밖의 말을 보여 주고, 빈칸마다 입력칸을 둔다
-- - stage.answer_template: 화면에 보여 줄 문장. 빈칸 자리는 {1}, {2} … (정답 값은 들어 있지 않다)
-- - stage_answer.blank_no: 그 표현이 몇 번째 빈칸의 허용 표현인지. 0 = 빈칸이 아닌 정답(문장 전체)·필터 전용 단어
--   빈칸 표현(여행객, 물 …)은 흔한 말이 많아서 스포 필터에 쓰지 않는다. 필터할 표현은 필터 전용 단어로 따로 넣는다
-- =====================================================================

ALTER TABLE stage
    ADD COLUMN answer_template VARCHAR(300) NULL AFTER question;

-- 같은 표현이 빈칸 정답이면서 필터 전용 단어일 수 있도록 UNIQUE 에 blank_no·filter_only 를 더한다
ALTER TABLE stage_answer
    ADD COLUMN blank_no INT NOT NULL DEFAULT 0 AFTER stage_id,
    DROP INDEX uk_stage_answer,
    ADD CONSTRAINT uk_stage_answer UNIQUE (stage_id, blank_no, filter_only, answer);
