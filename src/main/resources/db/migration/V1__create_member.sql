-- =====================================================================
-- snsAnimal B안 (SNS 방탈출) 스키마 1/4: 회원 · 인증
-- MySQL 8.4 / utf8mb4
-- A안 V1·V3 의 회원 관련 테이블을 그대로 가져왔다. 바뀐 점: member.status 에서 ONBOARDING 제거.
-- =====================================================================

CREATE TABLE member (
    id                  BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    login_id            VARCHAR(20)  NOT NULL,    -- 탈퇴 시 deleted_{id}
    email               VARCHAR(100) NOT NULL,    -- 가입 시 인증. 탈퇴 시 deleted_{id}@withdrawn.local
    password            VARCHAR(255) NULL,        -- BCrypt, 탈퇴 시 NULL
    nickname            VARCHAR(10)  NOT NULL,    -- 탈퇴 시 탈퇴회원{id}
    role                VARCHAR(20)  NOT NULL,    -- USER / ADMIN
    status              VARCHAR(20)  NOT NULL,    -- ACTIVE / WITHDRAWN
    nickname_changed_at DATETIME(6)  NULL,        -- 30일 1회 변경 체크
    last_login_at       DATETIME(6)  NULL,        -- 마지막 로그인 (관리자 통계: 오늘 로그인한 사람)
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

-- 관리자가 건 제재 (PLAN.md 4장 관리자 페이지).
--   WRITE_BAN 글쓰기 금지: 글·댓글 쓰기만 막는다
--   SUSPEND   계정 정지  : 로그인·토큰 재발급을 막고(모든 기기 로그아웃), 글쓰기도 막는다
-- 걸려 있는 제재 = lifted_at IS NULL AND starts_at <= 지금 AND (ends_at IS NULL OR ends_at > 지금). ends_at NULL = 영구
-- 끝나거나 해제된 제재도 지우지 않는다 (회원별 제재 기록)
CREATE TABLE member_sanction (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id  BIGINT       NOT NULL,             -- 제재 받은 회원
    type       VARCHAR(20)  NOT NULL,             -- WRITE_BAN / SUSPEND
    reason     VARCHAR(300) NOT NULL,
    starts_at  DATETIME(6)  NOT NULL,
    ends_at    DATETIME(6)  NULL,                 -- NULL = 영구
    admin_id   BIGINT       NOT NULL,             -- 건 관리자
    lifted_at  DATETIME(6)  NULL,                 -- 해제한 시각
    lifted_by  BIGINT       NULL,                 -- 해제한 관리자
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT fk_member_sanction_member    FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_member_sanction_admin     FOREIGN KEY (admin_id)  REFERENCES member (id),
    CONSTRAINT fk_member_sanction_lifted_by FOREIGN KEY (lifted_by) REFERENCES member (id),
    -- 글쓰기·로그인 때마다 "이 회원에게 걸려 있는 제재" 를 찾는다
    INDEX idx_member_sanction_member (member_id, lifted_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 관리자 작업 기록 (누가 언제 무엇을 누구에게 왜). 화면·API 에서 지울 수 없다 (PLAN.md 4장)
CREATE TABLE admin_action_log (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    admin_id    BIGINT       NOT NULL,
    -- SANCTION / LIFT_SANCTION / FORCE_WITHDRAW / DELETE_POST / DELETE_COMMENT
    -- / UPDATE_STAGE_CONTENT / ADD_STAGE_ANSWER / UPDATE_TURTLE_SOUP / UPDATE_DIALOGUE / UPDATE_STAGE_IMAGES / DELETE_WITHDRAWN
    action      VARCHAR(30)  NOT NULL,
    target_type VARCHAR(20)  NOT NULL,            -- MEMBER / SANCTION / POST / COMMENT / STAGE / WITHDRAWN_MEMBER
    target_id   BIGINT       NOT NULL,
    detail      VARCHAR(500) NULL,                -- 사유 등
    created_at  DATETIME(6)  NOT NULL,
    CONSTRAINT fk_admin_action_log_admin FOREIGN KEY (admin_id) REFERENCES member (id),
    INDEX idx_admin_action_log_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 로그인 유지용 Refresh 토큰 (기기별로 여러 개). DB에는 SHA-256 해시만, 재발급마다 교체(rotation)
CREATE TABLE refresh_token (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id  BIGINT      NOT NULL,
    token_hash CHAR(64)    NOT NULL,              -- SHA-256 hex
    expires_at DATETIME(6) NOT NULL,              -- 발급 후 14일
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_member FOREIGN KEY (member_id) REFERENCES member (id),
    INDEX idx_refresh_token_member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
