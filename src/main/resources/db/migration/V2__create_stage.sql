-- =====================================================================
-- 스키마 2/4: 방(단계) · 방 콘텐츠 · 정답 · 진행 상태 · 기록  (PLAN.md 5장)
-- - 방은 부(部)에 속하고, 부 안에서 stage_no 순서로 진행한다. 화면에는 'N단계'로만 보인다 (이름·동물 없음)
-- - 정답은 서버에서만 비교한다. 정답·진상 값은 어떤 API 응답에도 담지 않는다
-- - 이야기·퍼즐·정답 원고는 공개 저장소에 두지 않는다. 시드(V4)는 방의 틀만 만들고,
--   내용은 관리자 API(/api/admin/stages/{id}/...)로 배포 서버에서 넣는다
-- - 파생 값은 저장하지 않는다: "현재 구간에서 쓴 시도 횟수"는 answer_attempt 를 세서 구한다
-- =====================================================================

-- 방. 데이터 추가만으로 단계가 늘어난다 (V4 에서 1부 7개 시드)
CREATE TABLE stage (
    id          BIGINT        NOT NULL PRIMARY KEY,
    part_no     INT           NOT NULL,            -- 부 번호 (1부, 2부 ...)
    stage_no    INT           NOT NULL,            -- 부 안에서의 진행 순서 1, 2, 3 ...
    -- 단계 종류. 화면이 이 값에 따라 달라진다 (PLAN.md 5-1)
    -- TUTORIAL 튜토리얼 / TURTLE_SOUP 바다거북 스프 / PUZZLE 방탈출 퍼즐 / FINALE 마무리
    stage_type  VARCHAR(20)   NOT NULL,
    puzzle      TEXT          NOT NULL,            -- 플레이어에게 보이는 문제 글
    question    VARCHAR(200)  NULL,                -- 맞혀야 할 것 (예: "등대지기는 어디로 갔을까?")
    muse_intro  VARCHAR(1000) NULL,                -- 뮤즈의 말: 방에 들어왔을 때
    muse_solved VARCHAR(1000) NULL,                -- 뮤즈의 말: 풀었을 때 (탈출한 뒤에만 보여 준다)
    -- 바다거북 스프의 진상. 서버에서만 쓴다 (AI 판정관 프롬프트, MVP 5-1). 절대 응답에 담지 않는다
    truth       TEXT          NULL,
    -- 바다거북 스프 질문 자동완성 방인지 (PLAN.md 5-6, 1부 2단계 = 질문 연습 방).
    -- TRUE 면 예상 질문표의 '열린' 질문만 자동완성으로 보여 주고 그 질문만 받는다. AI 를 쓰지 않고 하루 질문 제한도 없다
    question_autocomplete BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_stage_part_no UNIQUE (part_no, stage_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 방의 정답 표기. 행으로 두어 한 방에 여러 개를 둘 수 있다
-- answer 는 정규화(공백 제거·소문자·끝 문장부호 제거)한 값으로 저장하고, 제출값도 같은 방식으로 정규화해서 비교한다
-- filter_only = TRUE 인 표기는 정답 판정에 쓰지 않고 스포 규칙 필터에만 쓴다 (PLAN.md 7-1).
--   바다거북 스프 정답은 문장 한 줄이라, 핵심 단어(예: 탈것 이름)를 필터 전용으로 따로 넣는다
CREATE TABLE stage_answer (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    stage_id    BIGINT       NOT NULL,
    answer      VARCHAR(100) NOT NULL,
    filter_only BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_stage_answer UNIQUE (stage_id, answer),
    CONSTRAINT fk_stage_answer_stage FOREIGN KEY (stage_id) REFERENCES stage (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 힌트. seq 순서대로 하나씩 연다 (연 개수는 stage_progress.hints_opened)
CREATE TABLE stage_hint (
    id       BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    stage_id BIGINT       NOT NULL,
    seq      INT          NOT NULL,                -- 1, 2, 3 ...
    text     VARCHAR(500) NOT NULL,
    CONSTRAINT uk_stage_hint UNIQUE (stage_id, seq),
    CONSTRAINT fk_stage_hint_stage FOREIGN KEY (stage_id) REFERENCES stage (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 방 이미지 (문제 글 아래에 처음부터 보여 준다, 방마다 3장까지). 이미지도 단서라서 공개 저장소(static/)에 두지 않고
-- 관리자 API 로 올려 DB 에 둔다. 지금 그 방에 있는 사람만 /api/rooms/current/images/{seq} 로 받는다 (PLAN.md 5-4-1)
CREATE TABLE stage_image (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    stage_id     BIGINT       NOT NULL,
    seq          INT          NOT NULL,            -- 1, 2, 3 (보여 주는 순서)
    alt_text     VARCHAR(200) NOT NULL,            -- 그림 설명 (화면 읽기 프로그램, 이미지가 안 뜰 때)
    content_type VARCHAR(20)  NOT NULL,            -- image/png / image/jpeg / image/webp (파일 앞부분으로 판별한 값)
    data         MEDIUMBLOB   NOT NULL,            -- 한 장 2MB 이하
    CONSTRAINT uk_stage_image UNIQUE (stage_id, seq),
    CONSTRAINT fk_stage_image_stage FOREIGN KEY (stage_id) REFERENCES stage (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 바다거북 스프 예상 질문표 (질문 → 판정). 판정관이 이 표로 답하고, AI 판정관(MVP 5-1)의 기준·검사용으로도 쓴다
-- 질문 자동완성 방(stage.question_autocomplete)에서는 질문이 연쇄로 열린다: parent_seq 질문을 물어야 이 질문이 열린다.
-- parent_seq 가 없으면 처음부터 열려 있다. 부모는 앞 번호이고 답이 YES 인 질문이어야 한다 (관리자 API 가 검사)
CREATE TABLE stage_expected_question (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    stage_id   BIGINT       NOT NULL,
    seq        INT          NOT NULL,
    question   VARCHAR(300) NOT NULL,
    verdict    VARCHAR(20)  NOT NULL,              -- YES / NO / IRRELEVANT / UNANSWERABLE
    parent_seq INT          NULL,                  -- 먼저 물어야 하는 질문의 seq (같은 방). NULL = 처음부터
    CONSTRAINT uk_stage_expected_question UNIQUE (stage_id, seq),
    CONSTRAINT fk_stage_expected_question_stage FOREIGN KEY (stage_id) REFERENCES stage (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 뮤즈와의 대화 대본 (PLAN.md 5-7). 1단계 튜토리얼, 3·5단계 대화가 같은 틀을 쓴다.
-- 대화는 step_no 순서로 진행한다. 한 단계 = 뮤즈 대사 여러 줄(MUSE) + 플레이어가 고를 수 있는 문장(REPLY).
-- 플레이어가 글자를 치면 화면이 REPLY 후보를 자동완성으로 제안하고, 하나를 고르면 다음 단계로 넘어간다.
-- REPLY 가 없는 단계가 대화의 끝이다. 뮤즈 대사의 {nickname} 은 플레이어 닉네임으로 바뀐다
CREATE TABLE stage_dialogue (
    id       BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    stage_id BIGINT       NOT NULL,
    step_no  INT          NOT NULL,                -- 0, 1, 2 ...
    kind     VARCHAR(10)  NOT NULL,                -- MUSE 뮤즈 대사 / REPLY 플레이어 선택지
    seq      INT          NOT NULL,                -- 같은 단계·종류 안에서의 순서
    text     VARCHAR(500) NOT NULL,
    CONSTRAINT uk_stage_dialogue UNIQUE (stage_id, step_no, kind, seq),
    CONSTRAINT fk_stage_dialogue_stage FOREIGN KEY (stage_id) REFERENCES stage (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 회원별 단계 진행. 가입하면 1단계 IN_PROGRESS 행이 생기고, 탈출하면 ESCAPED + 다음 단계 IN_PROGRESS 행.
CREATE TABLE stage_progress (
    id                BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id         BIGINT      NOT NULL,
    stage_id          BIGINT      NOT NULL,
    status            VARCHAR(20) NOT NULL,        -- IN_PROGRESS / ESCAPED
    started_at        DATETIME(6) NOT NULL,
    escaped_at        DATETIME(6) NULL,
    -- 정답 시도 구간: 첫 시도 시각부터 1시간, 그 안에서 최대 10번 (PLAN.md 5-3).
    -- 구간이 끝난 뒤의 첫 시도가 이 값을 새로 쓴다. 구간 안의 시도 횟수는 answer_attempt 로 센다.
    window_started_at DATETIME(6) NULL,
    dialogue_step     INT         NOT NULL DEFAULT 0, -- 뮤즈와의 대화를 어디까지 진행했는지 (stage_dialogue.step_no)
    hints_opened      INT         NOT NULL DEFAULT 0, -- 연 힌트 개수 (stage_hint 앞에서부터)
    created_at        DATETIME(6) NOT NULL,
    updated_at        DATETIME(6) NOT NULL,
    -- 회원당 진행 중인 단계는 하나뿐이어야 한다. MySQL 에는 "WHERE status = 'IN_PROGRESS'" 같은
    -- 부분 UNIQUE 인덱스가 없어서, 진행 중일 때만 member_id 를 갖는 생성 컬럼에 UNIQUE 를 건다
    -- (UNIQUE 는 NULL 끼리는 겹쳐도 허용 → 탈출한 행은 몇 개든 괜찮다). JPA 엔티티에는 매핑하지 않는다.
    in_progress_member_id BIGINT AS (IF(status = 'IN_PROGRESS', member_id, NULL)) STORED,
    CONSTRAINT uk_stage_progress_member_stage UNIQUE (member_id, stage_id),
    CONSTRAINT uk_stage_progress_in_progress  UNIQUE (in_progress_member_id),
    CONSTRAINT fk_stage_progress_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_stage_progress_stage  FOREIGN KEY (stage_id)  REFERENCES stage (id),
    -- 단계 채팅방: "이 단계에서 아직 진행 중인 작성자" 를 찾을 때
    INDEX idx_stage_progress_stage_status (stage_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 정답 제출 기록 (언제, 무엇을, 성공 여부). 진행 행이 있는 단계에만 제출할 수 있다 (복합 FK).
-- 동시 제출로 10번을 넘기지 않도록, 제출 시 stage_progress 행을 잠그고(SELECT ... FOR UPDATE) 센다.
CREATE TABLE answer_attempt (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id  BIGINT       NOT NULL,
    stage_id   BIGINT       NOT NULL,
    submitted  VARCHAR(100) NOT NULL,              -- 사용자가 낸 값 (정규화 전 원문)
    correct    BOOLEAN      NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT fk_answer_attempt_progress FOREIGN KEY (member_id, stage_id)
        REFERENCES stage_progress (member_id, stage_id),
    -- 구간 안 시도 횟수: WHERE member_id = ? AND stage_id = ? AND created_at >= window_started_at
    INDEX idx_answer_attempt_window (member_id, stage_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 바다거북 스프 질문 기록 (화면의 질문·답 목록, 나중에 질문 횟수 제한에 쓴다). 판정하지 못한 질문은 남기지 않는다
CREATE TABLE turtle_soup_question (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id  BIGINT       NOT NULL,
    stage_id   BIGINT       NOT NULL,
    question   VARCHAR(300) NOT NULL,
    verdict    VARCHAR(20)  NOT NULL,              -- YES / NO / IRRELEVANT / UNANSWERABLE
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT fk_turtle_soup_question_progress FOREIGN KEY (member_id, stage_id)
        REFERENCES stage_progress (member_id, stage_id),
    INDEX idx_turtle_soup_question_member (member_id, stage_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
