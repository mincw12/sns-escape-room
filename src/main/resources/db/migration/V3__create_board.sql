-- =====================================================================
-- 스키마 3/4: 게시판 (글 · 댓글 · 좋아요)  (PLAN.md 5-5, 6장)
-- 게시판은 세 가지다
--   전체 게시판      : stage_id IS NULL AND review_part_no IS NULL
--   단계별 채팅방    : stage_id = 단계 id            (1부 채팅방 안, 그 단계에 들어간 사람만)
--   후기 채팅방      : review_part_no = 부 번호       (그 부를 다 깬 사람만)
-- - 그 단계를 깨면, 진행 중에 쓴 내 글은 다른 사람에게 숨김 (본인만 보임). 숨김 여부는 저장하지 않고 계산한다:
--     숨김 = spoiler = FALSE 이고 작성자의 그 단계 stage_progress.status 가 ESCAPED 인 글
-- - 깬 뒤에 그 채팅방에 쓴 글은 숨기지 않고 스포글로 보여 준다 → 쓰는 순간 정해지므로 spoiler 로 저장한다
--   스포글은 그 단계를 아직 못 깬 사람에게 가려서 보여 준다 (화면에서 눌러서 보기)
--   (그 밖의 파생 값 — 좋아요 수·댓글 수·숨김 여부 — 은 저장하지 않는다)
-- - 댓글도 글과 같은 규칙 (comment.spoiler)
-- - 스포 판정으로 숨기는 기능(MVP 8번)은 그때 마이그레이션을 추가한다
-- =====================================================================

CREATE TABLE post (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    stage_id   BIGINT       NULL,                 -- 단계별 채팅방의 단계
    review_part_no INT      NULL,                 -- 후기 채팅방의 부 번호
    member_id  BIGINT       NOT NULL,             -- 작성자
    content    VARCHAR(500) NOT NULL,
    -- 깬 뒤에 쓴 글(스포글)인지. 작성할 때 작성자가 그 단계를 이미 깼으면 TRUE (PLAN.md 6-2). 다른 게시판 글은 FALSE
    spoiler    BOOLEAN      NOT NULL DEFAULT FALSE,
    edited_at  DATETIME(6)  NULL,                 -- 마지막 수정 시각 (화면에 "수정됨" 표시)
    deleted_at DATETIME(6)  NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    CONSTRAINT fk_post_stage  FOREIGN KEY (stage_id)  REFERENCES stage (id),
    CONSTRAINT fk_post_member FOREIGN KEY (member_id) REFERENCES member (id),
    -- 단계 게시판 글은 작성자가 그 단계에 들어간 적이 있어야 한다 (서비스의 접근 정책과 이중 보장).
    -- "지금 진행 중" 인지는 FK 로 표현할 수 없어서 서비스에서 확인한다.
    -- 이 FK 는 위 "숨김 계산" 의 조인 경로이기도 하다. 전체 게시판 글은 stage_id 가 NULL 이라 검사하지 않는다.
    CONSTRAINT fk_post_progress FOREIGN KEY (member_id, stage_id)
        REFERENCES stage_progress (member_id, stage_id),
    -- 한 글은 게시판 하나에만: 단계 채팅방과 후기 채팅방을 동시에 가질 수 없다
    CONSTRAINT ck_post_board CHECK (stage_id IS NULL OR review_part_no IS NULL),
    -- 피드: WHERE stage_id = ? (전체: IS NULL) AND id < :cursor ORDER BY id DESC LIMIT n
    INDEX idx_post_feed (stage_id, id),
    INDEX idx_post_review_feed (review_part_no, id),
    -- 위 복합 FK 용 + 내 보관함(작성자별 조회)
    INDEX idx_post_member_stage (member_id, stage_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 댓글. 단계 채팅방 글의 댓글도 글과 같은 규칙: 진행 중에 단 댓글은 깨면 숨김, 깬 뒤에 단 댓글은 스포 (post.stage_id 기준)
CREATE TABLE comment (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    post_id    BIGINT       NOT NULL,
    member_id  BIGINT       NOT NULL,
    content    VARCHAR(300) NOT NULL,
    spoiler    BOOLEAN      NOT NULL DEFAULT FALSE,  -- 깬 뒤에 단 댓글인지 (post.spoiler 와 같은 뜻)
    deleted_at DATETIME(6)  NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,             -- 삭제(soft delete)도 행을 바꾸므로 둔다
    CONSTRAINT fk_comment_post   FOREIGN KEY (post_id)   REFERENCES post (id),
    CONSTRAINT fk_comment_member FOREIGN KEY (member_id) REFERENCES member (id),
    -- 댓글 목록: WHERE post_id = ? AND id > :cursor ORDER BY id LIMIT n (오래된 순)
    INDEX idx_comment_post (post_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 한 사람이 한 글에 한 번만 (UNIQUE). 취소하면 행을 지운다.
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
