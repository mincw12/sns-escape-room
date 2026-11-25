package com.single.snsanimal.member;

/** 관리자가 거는 제재 (PLAN.md 4장 관리자 페이지) */
public enum SanctionType {
    /** 글쓰기 금지: 글·댓글 쓰기·고치기만 막는다 */
    WRITE_BAN,
    /** 계정 정지: 로그인·토큰 재발급을 막고 모든 기기 로그아웃. 글쓰기도 막는다 */
    SUSPEND
}
