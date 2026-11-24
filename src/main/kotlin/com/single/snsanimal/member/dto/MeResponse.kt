package com.single.snsanimal.member.dto

import com.single.snsanimal.member.MemberRole
import com.single.snsanimal.member.MemberStatus
import com.single.snsanimal.stage.dto.StageResponse

/** 내 정보. currentStage = 지금 진행 중인 방 (모든 방을 탈출했으면 null) */
data class MeResponse(
    val memberId: Long,
    val loginId: String,
    val email: String,
    val nickname: String,
    val role: MemberRole,
    val status: MemberStatus,
    val currentStage: StageResponse?,
    /** 1단계(튜토리얼)를 깼는지. false 면 화면이 게시판 메뉴를 숨기고 방탈출로 보낸다 (서버도 게시판 API 를 막는다) */
    val snsUnlocked: Boolean,
)
