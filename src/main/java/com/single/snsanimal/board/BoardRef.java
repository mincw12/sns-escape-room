package com.single.snsanimal.board;

/**
 * 어느 게시판인지 (PLAN.md 6장).
 * - ALL     : 전체 게시판 (1단계를 깬 회원 누구나)
 * - STAGE   : 1부 채팅방의 단계별 채팅방 (stageId). 그 단계에 들어간 사람만
 * - REVIEW  : 1부 채팅방의 후기 채팅방 (partNo). 그 부를 다 깬 사람만
 * - MYSTERY : 머더 미스터리 사건 후기 방 (caseId). 그 사건을 한 번이라도 끝낸 사람만 (튜토리얼과 상관없이)
 */
public record BoardRef(Type type, Long stageId, Integer partNo, Long caseId) {

    public enum Type { ALL, STAGE, REVIEW, MYSTERY }

    public static BoardRef all() {
        return new BoardRef(Type.ALL, null, null, null);
    }

    public static BoardRef stage(Long stageId) {
        return new BoardRef(Type.STAGE, stageId, null, null);
    }

    public static BoardRef review(Integer partNo) {
        return new BoardRef(Type.REVIEW, null, partNo, null);
    }

    public static BoardRef mystery(Long caseId) {
        return new BoardRef(Type.MYSTERY, null, null, caseId);
    }

    public boolean isStage() {
        return type == Type.STAGE;
    }

    public boolean isMystery() {
        return type == Type.MYSTERY;
    }
}
