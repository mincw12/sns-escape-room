-- =====================================================================
-- 퍼즐 테마 (세 번째 테마 '이름 없는 숫자', PLAN.md 6-6)
-- 순수 방탈출: 문양으로 된 퍼즐 4단계 (1 문양 스도쿠 · 2 문양 합 순서 · 3 문양 로직 · 4 수식 신호등).
-- - theme.kind 에 PUZZLE (값만 늘어난다, VARCHAR)
-- - puzzle_set  : 테마 하나에 퍼즐 묶음 하나. content = 문양 · 판 · 정답 · 수식 JSON (서버만 읽는다, 화면에는 지금 단계 판만)
-- - puzzle_play : 회원의 진행 (지금 단계, 다 깬 때)
-- - puzzle_equation_round / puzzle_equation_guess : 4단계 수식 신호등의 문제 한 판과 추측 (나온 문제 · 남은 기회는 서버가 센다)
-- 정답이 든 실제 내용은 시드에 넣지 않는다 (관리자 입력 · 로컬 DB)
-- =====================================================================

CREATE TABLE puzzle_set (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    theme_id   BIGINT       NOT NULL,
    title      VARCHAR(100) NOT NULL,
    content    MEDIUMTEXT   NOT NULL,             -- PuzzleContent JSON (정답 포함, 밖으로 내보내지 않는다)
    released   BOOLEAN      NOT NULL DEFAULT FALSE, -- 공개 전에는 관리자 · 테스트 계정만
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    CONSTRAINT uk_puzzle_set_theme UNIQUE (theme_id),
    CONSTRAINT fk_puzzle_set_theme FOREIGN KEY (theme_id) REFERENCES theme (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE puzzle_play (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    set_id        BIGINT      NOT NULL,
    member_id     BIGINT      NOT NULL,
    current_stage INT         NOT NULL DEFAULT 1,  -- 지금 풀고 있는 단계 (다 깨면 마지막 단계 그대로)
    cleared_at    DATETIME(6) NULL,                -- 마지막 단계를 깬 때
    created_at    DATETIME(6) NOT NULL,
    updated_at    DATETIME(6) NOT NULL,
    CONSTRAINT uk_puzzle_play UNIQUE (set_id, member_id),
    CONSTRAINT fk_puzzle_play_set FOREIGN KEY (set_id) REFERENCES puzzle_set (id),
    CONSTRAINT fk_puzzle_play_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE puzzle_equation_round (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    play_id       BIGINT      NOT NULL,
    problem_no    INT         NOT NULL,            -- content.equation.problems 의 번호 (0부터)
    attempts_left INT         NOT NULL,
    status        VARCHAR(20) NOT NULL,            -- PLAYING / CLEARED / FAILED
    created_at    DATETIME(6) NOT NULL,
    updated_at    DATETIME(6) NOT NULL,
    CONSTRAINT fk_puzzle_round_play FOREIGN KEY (play_id) REFERENCES puzzle_play (id),
    INDEX idx_puzzle_round_play (play_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE puzzle_equation_guess (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    round_id   BIGINT       NOT NULL,
    tokens     VARCHAR(200) NOT NULL,              -- 칸마다 문양 키 또는 기호, 공백으로 구분 (숫자는 문양 키로만)
    result     VARCHAR(50)  NOT NULL,              -- 칸마다 G 초록 / Y 노랑 / X 회색
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT fk_puzzle_guess_round FOREIGN KEY (round_id) REFERENCES puzzle_equation_round (id),
    INDEX idx_puzzle_guess_round (round_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
