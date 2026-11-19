package com.single.snsanimal.member.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank

/** 탈퇴 요청. 현재 비밀번호를 다시 확인한다 */
data class WithdrawRequest(
    @field:Schema(example = "abcd1234!")
    @field:NotBlank(message = "비밀번호를 입력해주세요.")
    val password: String?,
)
