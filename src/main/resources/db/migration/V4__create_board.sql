-- =====================================================================
-- 게시판: 글(피드) · 댓글 · 좋아요
-- - 게시판 = 전체 게시판 1개 + 동물 게시판 8개
--   · post.animal_id IS NULL  → 전체 게시판 (ACTIVE 회원 누구나)
--   · post.animal_id = 동물 id → 그 동물 게시판 (그 동물을 가진 회원만: member_animal 의 메인 + 해금한 서브)
-- - 좋아요 수·댓글 수는 저장하지 않고 집계한다 (설계서 1장: 파생 값 저장 안 함)
-- - 글의 "메인/서브" 표시도 저장하지 않는다: post.animal_id = 작성자의 main_animal_id 면 메인
-- - 글·댓글은 soft delete (deleted_at). 지운 글의 댓글·좋아요는 남지만 조회되지 않는다
-- =====================================================================

CREATE TABLE post (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    animal_id  BIGINT       NULL,                 -- 어느 동물 게시판. NULL = 전체 게시판
    member_id  BIGINT       NOT NULL,             -- 작성자
    content    VARCHAR(500) NOT NULL,
    edited_at  DATETIME(6)  NULL,                 -- 마지막 수정 시각 (화면에 "수정됨" 표시)
    deleted_at DATETIME(6)  NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    CONSTRAINT fk_post_animal FOREIGN KEY (animal_id) REFERENCES animal (id),
    CONSTRAINT fk_post_member FOREIGN KEY (member_id) REFERENCES member (id),
    -- 동물 게시판 글은 작성자가 그 동물을 가지고 있어야 한다 (서비스의 BoardAccessPolicy 와 이중 보장).
    -- 전체 게시판 글은 animal_id 가 NULL 이라 MySQL 이 이 FK 검사를 건너뛴다.
    CONSTRAINT fk_post_owned_animal FOREIGN KEY (member_id, animal_id)
        REFERENCES member_animal (member_id, animal_id),
    -- 피드: WHERE animal_id = ? (전체: IS NULL) AND id < :cursor ORDER BY id DESC LIMIT n
    INDEX idx_post_feed (animal_id, id),
    -- 위 복합 FK 용 인덱스. 작성자별 조회(member_id)에도 쓰인다
    INDEX idx_post_member_animal (member_id, animal_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE comment (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    post_id    BIGINT       NOT NULL,
    member_id  BIGINT       NOT NULL,
    content    VARCHAR(300) NOT NULL,
    deleted_at DATETIME(6)  NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,             -- 삭제(soft delete)도 행을 바꾸므로 둔다
    CONSTRAINT fk_comment_post   FOREIGN KEY (post_id)   REFERENCES post (id),
    CONSTRAINT fk_comment_member FOREIGN KEY (member_id) REFERENCES member (id),
    -- 댓글 목록: WHERE post_id = ? AND id > :cursor ORDER BY id LIMIT n (오래된 순)
    INDEX idx_comment_post (post_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 한 사람이 한 글에 한 번만 (UNIQUE). 취소하면 행을 지운다.
-- 본인 글 좋아요 허용 여부는 좋아요에 경험치를 붙일 때 정한다.
CREATE TABLE post_like (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    post_id    BIGINT      NOT NULL,
    member_id  BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_post_like UNIQUE (post_id, member_id),
    CONSTRAINT fk_post_like_post   FOREIGN KEY (post_id)   REFERENCES post (id),
    CONSTRAINT fk_post_like_member FOREIGN KEY (member_id) REFERENCES member (id),
    INDEX idx_post_like_member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
