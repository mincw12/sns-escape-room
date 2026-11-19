-- =====================================================================
-- snsAnimal 1단계 스키마 (회원 · 동물 · 성향 테스트 · 경험치 · 출석 · 해금)
-- MySQL 8.4 / utf8mb4
-- 기존 V1__create_member.sql 을 대체한다. (배포 전이므로 V1 재작성)
--
-- PHASE1_DESIGN.md 원본 대비 변경
--   - member / withdrawn_member: email 추가 (중복 불가, 탈퇴 시 보관)
--   - email_verification, member_recovery 추가 (가입 이메일 인증, 비밀 질문 찾기)
--   - member_profile → member_animal 복합 FK (메인 동물은 보유 동물이어야 함)
--   - test_attempt: 후보 동물 NULL 허용, updated_at 추가
--   - test_answer: agree NULL 허용 (출제 시 미리 생성)
-- =====================================================================

-- ---------------------------------------------------------------------
-- 동물 / 성향 테마 (마스터 데이터, V2에서 시드)
-- ---------------------------------------------------------------------
CREATE TABLE animal (
    id               BIGINT       NOT NULL PRIMARY KEY,
    code             VARCHAR(20)  NOT NULL,
    name             VARCHAR(20)  NOT NULL,
    description      VARCHAR(100) NOT NULL,
    display_order    INT          NOT NULL,
    face_url         VARCHAR(255) NOT NULL,      -- 고정 얼굴
    default_body_url VARCHAR(255) NOT NULL,      -- 몸 아이템 미착용 시
    CONSTRAINT uk_animal_code UNIQUE (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE test_theme (
    id             BIGINT      NOT NULL PRIMARY KEY,
    code           VARCHAR(20) NOT NULL,          -- SPEED / ENERGY / JUDGE
    name           VARCHAR(20) NOT NULL,          -- 속도 / 에너지 / 판단
    positive_label VARCHAR(20) NOT NULL,          -- 직진 / 함께 / 마음  (+1)
    negative_label VARCHAR(20) NOT NULL,          -- 신중 / 혼자 / 머리  (-1)
    CONSTRAINT uk_test_theme_code UNIQUE (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE animal_theme (
    animal_id BIGINT NOT NULL,
    theme_id  BIGINT NOT NULL,
    side      INT    NOT NULL,                    -- +1 / -1
    PRIMARY KEY (animal_id, theme_id),
    CONSTRAINT fk_animal_theme_animal FOREIGN KEY (animal_id) REFERENCES animal (id),
    CONSTRAINT fk_animal_theme_theme  FOREIGN KEY (theme_id)  REFERENCES test_theme (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------
-- 회원
-- ---------------------------------------------------------------------
CREATE TABLE member (
    id                  BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    login_id            VARCHAR(20)  NOT NULL,    -- 탈퇴 시 deleted_{id}
    email               VARCHAR(100) NOT NULL,    -- 가입 시 인증. 탈퇴 시 deleted_{id}@withdrawn.local
    password            VARCHAR(255) NULL,        -- BCrypt, 탈퇴 시 NULL
    nickname            VARCHAR(10)  NOT NULL,    -- 탈퇴 시 탈퇴회원{id}
    role                VARCHAR(20)  NOT NULL,    -- USER / ADMIN
    status              VARCHAR(20)  NOT NULL,    -- ONBOARDING / ACTIVE / WITHDRAWN
    nickname_changed_at DATETIME(6)  NULL,        -- 30일 1회 변경 체크
    created_at          DATETIME(6)  NOT NULL,
    updated_at          DATETIME(6)  NOT NULL,
    CONSTRAINT uk_member_login_id UNIQUE (login_id),
    CONSTRAINT uk_member_email    UNIQUE (email),
    CONSTRAINT uk_member_nickname UNIQUE (nickname)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 탈퇴한 원래 아이디·이메일·닉네임 보관. 30일 경과 후 관리자가 수동 삭제(삭제 시점 비공개).
CREATE TABLE withdrawn_member (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id    BIGINT       NOT NULL,
    login_id     VARCHAR(20)  NOT NULL,
    email        VARCHAR(100) NOT NULL,
    nickname     VARCHAR(10)  NOT NULL,
    withdrawn_at DATETIME(6)  NOT NULL,
    CONSTRAINT uk_withdrawn_member_member   UNIQUE (member_id),
    CONSTRAINT uk_withdrawn_member_login_id UNIQUE (login_id),
    CONSTRAINT uk_withdrawn_member_email    UNIQUE (email),
    CONSTRAINT uk_withdrawn_member_nickname UNIQUE (nickname),
    CONSTRAINT fk_withdrawn_member_member FOREIGN KEY (member_id) REFERENCES member (id),
    INDEX idx_withdrawn_member_withdrawn_at (withdrawn_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 가입 이메일 인증. 인증번호는 메일로 보내지 않고 화면에 표시한다 (가입 전용, 계정 찾기에는 사용하지 않음).
-- 가입 시 같은 email 의 가장 최근 행이 verified_at 이 있고 인증 유효시간 안이면 통과.
CREATE TABLE email_verification (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    email         VARCHAR(100) NOT NULL,
    code          CHAR(6)      NOT NULL,
    expires_at    DATETIME(6)  NOT NULL,          -- 발급 후 10분
    verified_at   DATETIME(6)  NULL,              -- 인증 성공 시각
    attempt_count INT          NOT NULL DEFAULT 0, -- 틀린 횟수. 5회 초과 시 무효
    created_at    DATETIME(6)  NOT NULL,
    INDEX idx_email_verification_email (email, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 아이디·비밀번호 찾기용 비밀 질문 (가입 시 등록, 1:1)
-- 아이디 찾기: email + 답 / 비밀번호 찾기: login_id + email + 답. 어느 쪽이 틀려도 같은 에러.
CREATE TABLE member_recovery (
    member_id    BIGINT       NOT NULL PRIMARY KEY,
    question     VARCHAR(30)  NOT NULL,           -- RecoveryQuestion enum 이름
    answer_hash  VARCHAR(255) NOT NULL,           -- 공백 제거 + 소문자로 정규화한 답의 BCrypt
    failed_count INT          NOT NULL DEFAULT 0, -- 연속 실패 횟수 (성공 시 0)
    locked_until DATETIME(6)  NULL,               -- 5회 실패 시 30분 잠금
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    CONSTRAINT fk_member_recovery_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 메인(unlock_step = 0) + 해금한 서브 동물. 한 번 해금하면 회수하지 않음.
-- member_profile 의 복합 FK가 참조하므로 member_profile 보다 먼저 생성한다.
CREATE TABLE member_animal (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id   BIGINT      NOT NULL,
    animal_id   BIGINT      NOT NULL,
    unlock_step INT         NOT NULL,
    unlocked_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_member_animal_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_member_animal_animal FOREIGN KEY (animal_id) REFERENCES animal (id),
    CONSTRAINT uk_member_animal_animal UNIQUE (member_id, animal_id),
    CONSTRAINT uk_member_animal_step   UNIQUE (member_id, unlock_step)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 게임 정보. 성향 테스트에서 동물을 고른 순간 생성(1:1, @MapsId). 메인 동물 변경 불가.
-- 저장 순서: member_animal(step 0) → member_profile (복합 FK 때문에)
CREATE TABLE member_profile (
    member_id      BIGINT       NOT NULL PRIMARY KEY,
    main_animal_id BIGINT       NOT NULL,
    exp            INT          NOT NULL DEFAULT 0,   -- 합계(캐시). 원본은 exp_history
    bio            VARCHAR(100) NULL,                 -- 가입 폼에서는 받지 않음. 프로필 수정으로만 입력
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    CONSTRAINT fk_member_profile_member FOREIGN KEY (member_id)      REFERENCES member (id),
    CONSTRAINT fk_member_profile_animal FOREIGN KEY (main_animal_id) REFERENCES animal (id),
    -- 메인 동물은 반드시 내가 보유한 동물이어야 한다 (member_animal 과 불일치 방지)
    CONSTRAINT fk_member_profile_owned_animal FOREIGN KEY (member_id, main_animal_id)
        REFERENCES member_animal (member_id, animal_id),
    INDEX idx_member_profile_animal_rank (main_animal_id, exp DESC)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------
-- 경험치 · 출석
-- ---------------------------------------------------------------------
CREATE TABLE exp_history (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id  BIGINT      NOT NULL,
    amount     INT         NOT NULL,              -- 증감(음수 가능)
    reason     VARCHAR(30) NOT NULL,              -- ATTENDANCE / BALANCE_HIT / ADMIN_ADJUST ...
    ref_id     BIGINT      NULL,                  -- 보상에는 항상 채운다(NULL이면 UNIQUE 미적용)
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_exp_history_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT uk_exp_history_reward UNIQUE (member_id, reason, ref_id),
    INDEX idx_exp_history_member_created (member_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE attendance (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id   BIGINT      NOT NULL,
    attend_date DATE        NOT NULL,             -- Asia/Seoul 기준
    created_at  DATETIME(6) NOT NULL,
    CONSTRAINT fk_attendance_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT uk_attendance_member_date UNIQUE (member_id, attend_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------
-- 동물 해금
-- ---------------------------------------------------------------------
CREATE TABLE unlock_rule (
    step         INT          NOT NULL PRIMARY KEY,   -- 1, 2, 3 ...
    required_exp INT          NOT NULL,
    description  VARCHAR(100) NOT NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------
-- 성향 테스트
-- ---------------------------------------------------------------------
CREATE TABLE test_question (
    id      BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    content VARCHAR(200) NOT NULL,
    active  BOOLEAN      NOT NULL DEFAULT TRUE    -- 수정 시 삭제하지 말고 비활성화 후 새로 추가
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 문항에 붙은 조건(1~3개). 조건 개수 = 이 테이블의 행 수(별도 저장 안 함).
CREATE TABLE test_question_theme (
    question_id BIGINT NOT NULL,
    theme_id    BIGINT NOT NULL,
    direction   INT    NOT NULL,                  -- +1 / -1
    PRIMARY KEY (question_id, theme_id),
    CONSTRAINT fk_tqt_question FOREIGN KEY (question_id) REFERENCES test_question (id),
    CONSTRAINT fk_tqt_theme    FOREIGN KEY (theme_id)    REFERENCES test_theme (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE test_attempt (
    id               BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id        BIGINT      NOT NULL,
    mode             VARCHAR(10) NOT NULL,        -- FAST / NORMAL / SLOW
    first_animal_id  BIGINT      NULL,            -- 1등 후보 (답변 제출 전 NULL)
    second_animal_id BIGINT      NULL,            -- 2등 후보 (답변 제출 전 NULL)
    chosen_animal_id BIGINT      NULL,            -- 유저 선택 전 NULL
    is_signup        BOOLEAN     NOT NULL,        -- true만 메인 동물 결정
    created_at       DATETIME(6) NOT NULL,
    updated_at       DATETIME(6) NOT NULL,        -- 후보·선택 저장 시 갱신
    CONSTRAINT fk_test_attempt_member FOREIGN KEY (member_id)        REFERENCES member (id),
    CONSTRAINT fk_test_attempt_first  FOREIGN KEY (first_animal_id)  REFERENCES animal (id),
    CONSTRAINT fk_test_attempt_second FOREIGN KEY (second_animal_id) REFERENCES animal (id),
    CONSTRAINT fk_test_attempt_chosen FOREIGN KEY (chosen_animal_id) REFERENCES animal (id),
    INDEX idx_test_attempt_member (member_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 출제할 때 문항마다 agree = NULL 로 미리 생성 → 이 행들이 "출제된 문항 목록"
-- 답변 제출 시 이 행들에만 값을 채운다 (출제되지 않은 문항 답변 차단)
CREATE TABLE test_answer (
    attempt_id  BIGINT  NOT NULL,
    question_id BIGINT  NOT NULL,
    agree       BOOLEAN NULL,                     -- 그렇다 true / 아니다 false / 미응답 NULL
    PRIMARY KEY (attempt_id, question_id),
    CONSTRAINT fk_test_answer_attempt  FOREIGN KEY (attempt_id)  REFERENCES test_attempt (id),
    CONSTRAINT fk_test_answer_question FOREIGN KEY (question_id) REFERENCES test_question (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
