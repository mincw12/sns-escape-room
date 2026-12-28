package com.single.snsanimal.board;

/**
 * 채팅방 입장 조건 (V26). 관리자 방은 고르고, 다른 방은 종류로 정해진다 (ChatRoom.access()).
 * - STARTED  : 그 테마를 시작한 사람 (방탈출 = 튜토리얼을 깬 사람, 머더 미스터리 = 사건을 시작, 퍼즐 = 퍼즐을 시작)
 * - FINISHED : 그 테마를 끝낸 사람 (방탈출 = 그 부를 다 깸, 머더 미스터리 = 엔딩을 봄, 퍼즐 = 다 깸)
 * - ANYONE   : 방탈출 튜토리얼을 깬 누구나 (전체 게시판과 같다)
 */
public enum ChatRoomAccess {
    STARTED, FINISHED, ANYONE
}
