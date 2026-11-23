-- =====================================================================
-- 스키마 2/4: 방(단계) · 정답 · 진행 상태 · 정답 제출 기록  (PLAN.md 5장)
-- - 단계 = 12간지 동물. 동물은 이름표일 뿐이고 순서는 stage_no
-- - 정답은 서버에서만 비교한다. 이 테이블들의 정답 값은 어떤 API 응답에도 담지 않는다
-- - 파생 값은 저장하지 않는다: "현재 구간에서 쓴 시도 횟수"는 answer_attempt 를 세서 구한다
-- =====================================================================

-- 방. 데이터 추가만으로 단계가 늘어난다 (V4 에서 첫 4개 시드)
CREATE TABLE stage (
    id          BIGINT       NOT NULL PRIMARY KEY,
    stage_no    INT          NOT NULL,             -- 1, 2, 3 ... (진행 순서)
    animal_code VARCHAR(20)  NOT NULL,             -- RAT / OX / TIGER / RABBIT ...
    animal_name VARCHAR(20)  NOT NULL,             -- 쥐 / 소 / 호랑이 / 토끼 ...
    title       VARCHAR(100) NOT NULL,             -- 방 이름
    puzzle      TEXT         NOT NULL,             -- 퍼즐 본문 (직접 제작)
    CONSTRAINT uk_stage_no          UNIQUE (stage_no),
    CONSTRAINT uk_stage_animal_code UNIQUE (animal_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 방의 정답. 한 방에 여러 표기를 허용할 수 있게 행으로 둔다 (예: "달빛", "moonlight")
-- answer 는 정규화(공백 제거·소문자)한 값으로 저장하고, 제출값도 같은 방식으로 정규화해서 비교한다
-- ※ 공개 저장소에 정답이 올라가지 않도록 이 테이블은 시드 파일로 채우지 않는다 (V4 주석 참고)
CREATE TABLE stage_answer (
    id       BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    stage_id BIGINT       NOT NULL,
    answer   VARCHAR(100) NOT NULL,
    CONSTRAINT uk_stage_answer UNIQUE (stage_id, answer),
    CONSTRAINT fk_stage_answer_stage FOREIGN KEY (stage_id) REFERENCES stage (id)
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
    -- 단계 게시판 피드: "이 단계에서 아직 진행 중인 작성자" 를 찾을 때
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
