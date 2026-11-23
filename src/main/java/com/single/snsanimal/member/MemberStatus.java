package com.single.snsanimal.member;

public enum MemberStatus {
    /** 활동 중. 가입하면 바로 이 상태이고 1단계 방이 시작된다 */
    ACTIVE,
    /** 탈퇴 (soft delete) */
    WITHDRAWN
}
