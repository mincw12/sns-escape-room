package com.single.snsanimal.board;

/**
 * 어느 게시판인지 (PLAN.md 6장).
 * - 전체 게시판 : room = null (1단계를 깬 회원 누구나)
 * - 채팅방      : room = 테마의 채팅방 (단계 방 · 후기 방). 누가 들어가는지는 테마 종류로 정한다 (BoardAccessPolicy)
 */
public record BoardRef(ChatRoom room) {

    private static final BoardRef ALL = new BoardRef(null);

    public static BoardRef all() {
        return ALL;
    }

    public static BoardRef of(ChatRoom room) {
        return room == null ? ALL : new BoardRef(room);
    }

    public boolean isAll() {
        return room == null;
    }

    /** 방탈출 단계 방인지 (진행 중 글 숨김 · 깬 뒤 스포글 규칙) */
    public boolean isStage() {
        return room != null && room.isStage();
    }

    public boolean isMysteryReview() {
        return room != null && room.isMysteryReview();
    }

    /** 단계 방의 단계 id. 아니면 null */
    public Long stageId() {
        return isStage() ? room.getStageId() : null;
    }
}
