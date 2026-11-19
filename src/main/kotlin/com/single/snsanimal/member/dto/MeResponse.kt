package com.single.snsanimal.member.dto

import com.single.snsanimal.member.MemberRole
import com.single.snsanimal.member.MemberStatus

/** 내 정보. 메인 동물은 성향 테스트 작업 때 추가 (지금은 member_profile 이 아직 없음) */
data class MeResponse(
    val memberId: Long,
    val loginId: String,
    val email: String,
    val nickname: String,
    val role: MemberRole,
    val status: MemberStatus,
)
