package com.single.snsanimal.member.dto

import com.single.snsanimal.member.MemberStatus

/** 회원가입 응답 { "memberId": 1, "nickname": "토끼좋아", "status": "ONBOARDING" } */
data class SignupResponse(
    val memberId: Long,
    val nickname: String,
    val status: MemberStatus,
)
