package com.single.snsanimal.stage;

public enum StageProgressStatus {
    /** 이 방에 있다. 회원당 하나만 (DB 생성 컬럼 UNIQUE 로 보장) */
    IN_PROGRESS,
    /** 이 방을 탈출했다. 이 방의 게시판·채팅에는 다시 들어갈 수 없다 */
    ESCAPED
}
