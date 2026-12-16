-- =====================================================================
-- 머더 미스터리 테마 (PLAN.md 6-5, 2026-12-17). 방탈출(stage)과 다른 게임 방식이라 표를 따로 둔다.
-- 플레이어는 현장 보고로 단서를 모으고, 인물을 심문하고, 단계마다 추리를 내고, 마지막 단계에서 범인을 지목한다.
--
-- 사건 내용 (관리자가 넣는다. 정답 · 대사 · 단서는 이 파일에 넣지 않는다)
-- - mystery_case            : 사건 하나 (테마 하나에 하나). 첫 교신 글, 보고하는 사람 이름, 볼 게 없을 때의 말
-- - mystery_stage           : 추리 단계 (1 · 2 · 3 …). 묻는 말, 여럿 고르는지, 함께 낼 증거 수, 맞혔을 때의 말
-- - mystery_option          : 단계의 고를 것 (시각 · 사람 …) 과 정답 여부
-- - mystery_stage_evidence  : 그 단계에서 증거로 인정하는 단서
-- - mystery_npc             : 인물. 모르는 질문 · 증거에 하는 기본 말
-- - mystery_clue            : 단서. 처음부터 가진 것(initial) / 현장에서 찾는 것(location) / 수첩에 적어야 생기는 말(둘 다 아님)
-- - mystery_question        : 준비된 질문 (+ 직접 묻기용 열쇠 낱말 mystery_question_keyword)
-- - mystery_dialogue        : 인물이 질문 · 증거에 하는 말. opens_at_stage 가 가장 큰 줄을 쓴다 (단계마다 말이 바뀔 수 있다)
--                             note_clue_id: 이 말을 수첩에 적으면 생기는 단서 (화면에는 알리지 않는다)
-- - mystery_ending          : 엔딩 (TRUE 진실 · INSUFFICIENT 증거 부족 · WRONGFUL 누명). option_id 가 있으면 그 사람을 지목했을 때만
--
-- 플레이 기록
-- - play_session  : 회원의 한 판. 지금 단계, 걸린 시간(탭을 옮기면 멈춘 시간, 화면이 보낸다), 엔딩
-- - session_event : 행동 하나. 가진 단서 · 대화 · 수첩은 이 기록으로 되살린다 (따로 저장하지 않는다)
-- =====================================================================

ALTER TABLE theme
    ADD COLUMN kind VARCHAR(20) NOT NULL DEFAULT 'ESCAPE' AFTER slug; -- ESCAPE 방탈출 / MYSTERY 머더 미스터리

CREATE TABLE mystery_case (
    id            BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    theme_id      BIGINT        NOT NULL,
    title         VARCHAR(100)  NOT NULL,
    intro         TEXT          NOT NULL,             -- 시작할 때 보이는 글 (줄마다 한 문단)
    reporter_name VARCHAR(30)   NOT NULL,             -- 현장 보고를 하는 사람 이름
    nothing_line  VARCHAR(500)  NOT NULL,             -- 그곳에 더 볼 게 없을 때의 보고
    released      BOOLEAN       NOT NULL DEFAULT FALSE, -- 공개 전에는 관리자 · 테스트 계정만 플레이
    created_at    DATETIME(6)   NOT NULL,
    updated_at    DATETIME(6)   NOT NULL,
    CONSTRAINT uk_mystery_case_theme UNIQUE (theme_id),
    CONSTRAINT fk_mystery_case_theme FOREIGN KEY (theme_id) REFERENCES theme (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_stage (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id        BIGINT       NOT NULL,
    stage_no       INT          NOT NULL,             -- 1 부터. 가장 큰 번호가 범인 지목 단계
    title          VARCHAR(50)  NOT NULL,             -- '언제 일어났나'
    question       VARCHAR(200) NOT NULL,             -- '사건은 언제 일어났습니까?'
    multiple       BOOLEAN      NOT NULL DEFAULT FALSE, -- 여럿 고르는지
    evidence_count INT          NOT NULL DEFAULT 0,   -- 함께 낼 증거 수 (0 = 증거 없음)
    solved_line    VARCHAR(500) NULL,                 -- 맞혔을 때 보고하는 말
    CONSTRAINT uk_mystery_stage UNIQUE (case_id, stage_no),
    CONSTRAINT fk_mystery_stage_case FOREIGN KEY (case_id) REFERENCES mystery_case (id),
    CONSTRAINT ck_mystery_stage_no CHECK (stage_no >= 1),
    CONSTRAINT ck_mystery_stage_evidence CHECK (evidence_count >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_option (
    id       BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    stage_id BIGINT       NOT NULL,
    seq      INT          NOT NULL,
    label    VARCHAR(100) NOT NULL,
    correct  BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_mystery_option UNIQUE (stage_id, seq),
    CONSTRAINT fk_mystery_option_stage FOREIGN KEY (stage_id) REFERENCES mystery_stage (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_npc (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id      BIGINT       NOT NULL,
    seq          INT          NOT NULL,
    name         VARCHAR(30)  NOT NULL,
    role         VARCHAR(100) NULL,                   -- 화면에 보이는 한 줄 소개
    default_line VARCHAR(500) NOT NULL,               -- 준비되지 않은 질문 · 증거에 하는 말
    CONSTRAINT uk_mystery_npc UNIQUE (case_id, seq),
    CONSTRAINT fk_mystery_npc_case FOREIGN KEY (case_id) REFERENCES mystery_case (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_clue (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id        BIGINT       NOT NULL,
    seq            INT          NOT NULL,
    name           VARCHAR(50)  NOT NULL,
    body           TEXT         NOT NULL,             -- 수첩에 적히는 내용
    initial        BOOLEAN      NOT NULL DEFAULT FALSE, -- 처음부터 수첩에 있다
    location       VARCHAR(50)  NULL,                 -- 현장 보고로 찾는 곳 (없으면 보고로는 못 찾는다)
    report_line    VARCHAR(500) NULL,                 -- 찾았을 때 보고하는 말
    opens_at_stage INT          NOT NULL DEFAULT 1,   -- 이 단계부터 찾을 수 있다
    CONSTRAINT uk_mystery_clue UNIQUE (case_id, seq),
    CONSTRAINT fk_mystery_clue_case FOREIGN KEY (case_id) REFERENCES mystery_case (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_stage_evidence (
    stage_id BIGINT NOT NULL,
    clue_id  BIGINT NOT NULL,
    PRIMARY KEY (stage_id, clue_id),
    CONSTRAINT fk_mystery_stage_evidence_stage FOREIGN KEY (stage_id) REFERENCES mystery_stage (id),
    CONSTRAINT fk_mystery_stage_evidence_clue FOREIGN KEY (clue_id) REFERENCES mystery_clue (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_question (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id        BIGINT       NOT NULL,
    seq            INT          NOT NULL,
    text           VARCHAR(200) NOT NULL,
    opens_at_stage INT          NOT NULL DEFAULT 1,
    CONSTRAINT uk_mystery_question UNIQUE (case_id, seq),
    CONSTRAINT fk_mystery_question_case FOREIGN KEY (case_id) REFERENCES mystery_case (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_question_keyword (
    question_id BIGINT      NOT NULL,
    keyword     VARCHAR(20) NOT NULL,
    PRIMARY KEY (question_id, keyword),
    CONSTRAINT fk_mystery_question_keyword FOREIGN KEY (question_id) REFERENCES mystery_question (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_dialogue (
    id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    npc_id         BIGINT        NOT NULL,
    question_id    BIGINT        NULL,                -- 질문에 하는 말이면
    clue_id        BIGINT        NULL,                -- 증거에 하는 말이면 (둘 중 하나만)
    opens_at_stage INT           NOT NULL DEFAULT 1,
    line           VARCHAR(1000) NOT NULL,
    note_clue_id   BIGINT        NULL,                -- 이 말을 수첩에 적으면 생기는 단서
    CONSTRAINT fk_mystery_dialogue_npc FOREIGN KEY (npc_id) REFERENCES mystery_npc (id),
    CONSTRAINT fk_mystery_dialogue_question FOREIGN KEY (question_id) REFERENCES mystery_question (id),
    CONSTRAINT fk_mystery_dialogue_clue FOREIGN KEY (clue_id) REFERENCES mystery_clue (id),
    CONSTRAINT fk_mystery_dialogue_note_clue FOREIGN KEY (note_clue_id) REFERENCES mystery_clue (id),
    CONSTRAINT ck_mystery_dialogue_target CHECK ((question_id IS NULL) <> (clue_id IS NULL))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE mystery_ending (
    id        BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id   BIGINT       NOT NULL,
    kind      VARCHAR(20)  NOT NULL,                  -- TRUE / INSUFFICIENT / WRONGFUL
    option_id BIGINT       NULL,                      -- 이 사람을 지목했을 때만 (없으면 그 종류의 기본 엔딩)
    title     VARCHAR(50)  NOT NULL,
    body      TEXT         NOT NULL,
    CONSTRAINT fk_mystery_ending_case FOREIGN KEY (case_id) REFERENCES mystery_case (id),
    CONSTRAINT fk_mystery_ending_option FOREIGN KEY (option_id) REFERENCES mystery_option (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE play_session (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id       BIGINT      NOT NULL,
    member_id     BIGINT      NOT NULL,
    status        VARCHAR(20) NOT NULL,               -- PLAYING / FINISHED / ABANDONED(다시 시작)
    current_stage INT         NOT NULL DEFAULT 1,
    elapsed_ms    BIGINT      NOT NULL DEFAULT 0,
    ending_kind   VARCHAR(20) NULL,                   -- TRUE / INSUFFICIENT / WRONGFUL (엔딩 글이 없어도 남는다)
    ending_id     BIGINT      NULL,
    finished_at   DATETIME(6) NULL,
    created_at    DATETIME(6) NOT NULL,
    updated_at    DATETIME(6) NOT NULL,
    CONSTRAINT fk_play_session_case FOREIGN KEY (case_id) REFERENCES mystery_case (id),
    CONSTRAINT fk_play_session_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_play_session_ending FOREIGN KEY (ending_id) REFERENCES mystery_ending (id),
    INDEX idx_play_session_member (member_id, case_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE session_event (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    session_id     BIGINT       NOT NULL,
    kind           VARCHAR(20)  NOT NULL,             -- REPORT / QUESTION / EVIDENCE / NOTE / DEDUCTION
    stage_no       INT          NOT NULL,             -- 행동했을 때의 단계
    npc_id         BIGINT       NULL,
    question_id    BIGINT       NULL,
    location       VARCHAR(50)  NULL,                 -- REPORT: 살펴본 곳
    clue_id        BIGINT       NULL,                 -- EVIDENCE: 보여 준 단서
    ref_event_id   BIGINT       NULL,                 -- NOTE: 적은 대화 / EVIDENCE: 보여 준 수첩 메모
    dialogue_id    BIGINT       NULL,                 -- QUESTION · EVIDENCE: 인물이 한 말 (없으면 기본 말)
    gained_clue_id BIGINT       NULL,                 -- REPORT: 찾은 단서 / NOTE: 적어서 생긴 단서
    answer         VARCHAR(500) NULL,                 -- DEDUCTION: 고른 것과 증거 ('o:1,2|c:3|n:10')
    correct        BOOLEAN      NULL,                 -- DEDUCTION: 맞혔는지
    created_at     DATETIME(6)  NOT NULL,
    CONSTRAINT fk_session_event_session FOREIGN KEY (session_id) REFERENCES play_session (id),
    INDEX idx_session_event_session (session_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
