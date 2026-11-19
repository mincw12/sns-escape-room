package com.single.snsanimal.member;

public enum MemberStatus {
    /** 가입만 하고 성향 테스트 전 */
    ONBOARDING,
    /** 테스트 완료, 메인 동물 배정됨 */
    ACTIVE,
    /** 탈퇴 (soft delete) */
    WITHDRAWN
}
