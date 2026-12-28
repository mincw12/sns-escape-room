package com.single.snsanimal.board;

/**
 * 채팅방 종류 (chat_room.kind, V24 · V26). 화면 순서도 이 순서 (같은 부 안에서)
 * - STAGE   : 방탈출 단계 방
 * - PLAYING : 함께 푸는 방 (머더 미스터리 · 퍼즐, 테마를 시작한 사람)
 * - CUSTOM  : 관리자가 만든 방 (이름 · 입장 조건을 고른다)
 * - REVIEW  : 후기 방 (끝낸 사람)
 */
public enum ChatRoomKind {
    STAGE, PLAYING, CUSTOM, REVIEW
}
