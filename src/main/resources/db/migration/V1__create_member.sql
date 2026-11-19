-- 회원
-- main_animal_id(메인 동물)는 animal 테이블을 만들 때 별도 마이그레이션으로 추가
CREATE TABLE member
(
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    email      VARCHAR(100) NOT NULL,
    password   VARCHAR(255) NOT NULL COMMENT 'BCrypt 해시',
    nickname   VARCHAR(10)  NOT NULL,
    role       VARCHAR(20)  NOT NULL COMMENT 'USER, ADMIN',
    status     VARCHAR(20)  NOT NULL COMMENT 'ONBOARDING, ACTIVE, WITHDRAWN',
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    deleted_at DATETIME(6)  NULL COMMENT '탈퇴 시각 (soft delete)',
    PRIMARY KEY (id),
    CONSTRAINT uk_member_email UNIQUE (email),
    CONSTRAINT uk_member_nickname UNIQUE (nickname)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
