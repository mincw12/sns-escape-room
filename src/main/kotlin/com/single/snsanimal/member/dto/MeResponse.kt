package com.single.snsanimal.member.dto

import com.single.snsanimal.animaltest.dto.AnimalResponse
import com.single.snsanimal.member.MemberRole
import com.single.snsanimal.member.MemberStatus

/** 내 정보. mainAnimal 은 성향 테스트에서 동물을 고르기 전(ONBOARDING)에는 null */
data class MeResponse(
    val memberId: Long,
    val loginId: String,
    val email: String,
    val nickname: String,
    val role: MemberRole,
    val status: MemberStatus,
    val mainAnimal: AnimalResponse?,
)
