package com.single.snsanimal.member.dto

/** 이메일/닉네임 중복 확인 응답 { "available": true } — true 면 사용 가능 */
data class DuplicateCheckResponse(
    val available: Boolean,
)
