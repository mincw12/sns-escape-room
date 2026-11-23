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
