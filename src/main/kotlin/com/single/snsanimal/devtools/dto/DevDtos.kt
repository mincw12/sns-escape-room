package com.single.snsanimal.devtools.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull

/** 개발용: 테스트 계정 하나와 지금 1부 단계 (8 = 클리어) */
data class DevAccountResponse(
    val memberId: Long,
    val loginId: String,
    val nickname: String,
    val admin: Boolean,
    val stageNo: Int,
)

data class DevMoveRequest(
    @field:Schema(example = "3", description = "1~7, 8 = 1부 클리어")
    @field:NotNull @field:Min(1) @field:Max(8)
    val stageNo: Int?,
)
