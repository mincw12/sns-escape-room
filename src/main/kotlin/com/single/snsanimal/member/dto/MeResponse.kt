package com.single.snsanimal.member.dto

import com.single.snsanimal.animal.dto.AnimalResponse
import com.single.snsanimal.member.MemberRole
import com.single.snsanimal.member.MemberStatus

/** 내 정보. mainAnimal 은 member_profile 이 없으면 null (단계 진행 기능으로 바뀔 예정) */
data class MeResponse(
    val memberId: Long,
    val loginId: String,
    val email: String,
    val nickname: String,
    val role: MemberRole,
    val status: MemberStatus,
    val mainAnimal: AnimalResponse?,
)
