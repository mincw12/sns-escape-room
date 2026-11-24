package com.single.snsanimal.board;

/**
 * 어느 게시판인지 (PLAN.md 6장).
 * - ALL    : 전체 게시판 (1단계를 깬 회원 누구나)
 * - STAGE  : 1부 채팅방의 단계별 채팅방 (stageId). 그 단계에 들어간 사람만
 * - REVIEW : 1부 채팅방의 후기 채팅방 (partNo). 그 부를 다 깬 사람만
 */
public record BoardRef(Type type, Long stageId, Integer partNo) {

    public enum Type { ALL, STAGE, REVIEW }

    public static BoardRef all() {
        return new BoardRef(Type.ALL, null, null);
    }

    public static BoardRef stage(Long stageId) {
        return new BoardRef(Type.STAGE, stageId, null);
    }

    public static BoardRef review(Integer partNo) {
        return new BoardRef(Type.REVIEW, null, partNo);
    }

    public boolean isStage() {
        return type == Type.STAGE;
    }
}
