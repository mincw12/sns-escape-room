-- =====================================================================
-- 로그인 유지용 Refresh 토큰 (기기별로 여러 개 허용)
-- - 토큰 원문은 브라우저 HttpOnly 쿠키에만 있고, DB에는 SHA-256 해시만 저장한다
--   (DB가 유출돼도 원문을 몰라 로그인 유지에 쓸 수 없음)
-- - 재발급할 때마다 기존 행을 지우고 새 행을 만든다 (rotation)
-- - 로그아웃: 그 기기의 행만 삭제 / 비밀번호 재설정: 회원의 모든 행 삭제
-- =====================================================================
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
