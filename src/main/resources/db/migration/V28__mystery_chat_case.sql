-- =====================================================================
-- 머더 미스터리 엔진 넓히기 (2026-12-29, PLAN.md 6-8 — 열세 시 2부)
-- 모두 사건 내용에 있을 때만 켜지는 기능이라 이미 있는 사건(6-5)은 그대로 동작한다.
-- - mystery_case.chat_mode       : 1대1 대화 방식 (인물마다 지금 물을 수 있는 질문 목록, 단계 진행 없음)
-- - mystery_case.memo_clue_id    : 이 단서를 얻으면 의심 메모를 한 번 적는다
-- - mystery_case.hidden_question : 엔딩 뒤 히든 문제 (허용 답은 mystery_hidden_answer)
-- - mystery_clue.hidden          : 히든 문제를 열면 수첩에 더해지는 자료
-- - mystery_question.broadcast_clue_id : 이 단서를 얻으면 모두에게 보내지는 질문 (답이 한꺼번에 온다)
-- - mystery_dialogue.gives_clue_id     : 이 말을 들으면 바로 수첩에 들어가는 단서
-- - mystery_dialogue_requirement : 말이 열리는 조건 = 가진 단서 묶음 (묶음 안은 모두, 묶음끼리는 하나만)
-- - mystery_combination          : 수첩의 단서 두 개를 맞대 보면 생기는 단서 (clue_a_id < clue_b_id)
-- - mystery_stage.slot           : 같은 단계 번호의 여러 줄 = 한 번에 내는 칸 나눈 지목. UNIQUE 를 (사건, 단계, 칸)으로
-- - mystery_stage.open_clue_id · daily_attempts : 이 단서를 얻으면 열리는 지목 · 서울 날짜로 하루 몇 번
-- - session_event.score · play_day : 칸 나눈 지목에서 맞은 칸 수 · 지목한 날 (서울)
-- 새 행동 종류(session_event.kind): COMPARE 맞대 보기 / MEMO 의심 메모 / HIDDEN 히든 문제 열기 / SOLVE 히든 답
-- 새 엔딩 종류(mystery_ending.kind): HIDDEN
-- =====================================================================

ALTER TABLE mystery_case
    ADD COLUMN chat_mode       BOOLEAN      NOT NULL DEFAULT FALSE AFTER nothing_line,
    ADD COLUMN memo_clue_id    BIGINT       NULL AFTER chat_mode,
    ADD COLUMN hidden_question VARCHAR(500) NULL AFTER memo_clue_id;

CREATE TABLE mystery_hidden_answer (
    case_id BIGINT       NOT NULL,
    answer  VARCHAR(100) NOT NULL,
    PRIMARY KEY (case_id, answer),
    CONSTRAINT fk_mystery_hidden_answer_case FOREIGN KEY (case_id) REFERENCES mystery_case (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

ALTER TABLE mystery_clue
    ADD COLUMN hidden BOOLEAN NOT NULL DEFAULT FALSE AFTER initial;

ALTER TABLE mystery_question
    ADD COLUMN broadcast_clue_id BIGINT NULL AFTER opens_at_stage,
    ADD CONSTRAINT fk_mystery_question_broadcast FOREIGN KEY (broadcast_clue_id) REFERENCES mystery_clue (id);

ALTER TABLE mystery_dialogue
    ADD COLUMN gives_clue_id BIGINT NULL AFTER note_clue_id,
    ADD CONSTRAINT fk_mystery_dialogue_gives_clue FOREIGN KEY (gives_clue_id) REFERENCES mystery_clue (id);

CREATE TABLE mystery_dialogue_requirement (
    dialogue_id BIGINT NOT NULL,
    group_no    INT    NOT NULL,
    clue_id     BIGINT NOT NULL,
    PRIMARY KEY (dialogue_id, group_no, clue_id),
    CONSTRAINT fk_mystery_requirement_dialogue FOREIGN KEY (dialogue_id) REFERENCES mystery_dialogue (id) ON DELETE CASCADE,
    CONSTRAINT fk_mystery_requirement_clue FOREIGN KEY (clue_id) REFERENCES mystery_clue (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_combination (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id        BIGINT       NOT NULL,
    clue_a_id      BIGINT       NOT NULL,
    clue_b_id      BIGINT       NOT NULL,
    result_clue_id BIGINT       NOT NULL,
    line           VARCHAR(500) NOT NULL,
    CONSTRAINT uk_mystery_combination UNIQUE (case_id, clue_a_id, clue_b_id),
    CONSTRAINT fk_mystery_combination_case FOREIGN KEY (case_id) REFERENCES mystery_case (id),
    CONSTRAINT fk_mystery_combination_a FOREIGN KEY (clue_a_id) REFERENCES mystery_clue (id),
    CONSTRAINT fk_mystery_combination_b FOREIGN KEY (clue_b_id) REFERENCES mystery_clue (id),
    CONSTRAINT fk_mystery_combination_result FOREIGN KEY (result_clue_id) REFERENCES mystery_clue (id),
    CONSTRAINT ck_mystery_combination_order CHECK (clue_a_id < clue_b_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 새 UNIQUE 를 먼저 만들고(사건 외래 키가 쓸 인덱스) 옛 것을 지운다 (V26 의 교훈)
ALTER TABLE mystery_stage
    ADD COLUMN slot           INT    NOT NULL DEFAULT 1 AFTER stage_no,
    ADD COLUMN open_clue_id   BIGINT NULL AFTER solved_line,
    ADD COLUMN daily_attempts INT    NULL AFTER open_clue_id,
    ADD CONSTRAINT uk_mystery_stage_slot UNIQUE (case_id, stage_no, slot),
    ADD CONSTRAINT fk_mystery_stage_open_clue FOREIGN KEY (open_clue_id) REFERENCES mystery_clue (id),
    ADD CONSTRAINT ck_mystery_stage_slot CHECK (slot >= 1),
    ADD CONSTRAINT ck_mystery_stage_daily CHECK (daily_attempts IS NULL OR daily_attempts >= 1);
ALTER TABLE mystery_stage DROP INDEX uk_mystery_stage;

ALTER TABLE session_event
    ADD COLUMN score    INT  NULL AFTER correct,
    ADD COLUMN play_day DATE NULL AFTER score;
