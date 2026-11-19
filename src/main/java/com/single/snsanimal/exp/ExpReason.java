package com.single.snsanimal.exp;

/** 경험치 증감 사유. 보상 사유는 ref_id 와 함께 UNIQUE (member_id, reason, ref_id) 로 중복 지급을 막는다 */
public enum ExpReason {
    /** 출석 보상. ref_id = attendance.id */
    ATTENDANCE,
    /** 밸런스 게임 예측 성공 (3단계) */
    BALANCE_HIT,
    /** 관리자 조정. ref_id 없음 (여러 번 가능) */
    ADMIN_ADJUST
}
