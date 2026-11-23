package com.single.snsanimal.auth.dto

import com.single.snsanimal.member.MemberStatus
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank

/** 로그인 요청. 형식 검사는 하지 않는다 (틀린 형식이어도 "아이디 또는 비밀번호가 일치하지 않습니다" 로 통일) */
data class LoginRequest(
    @field:Schema(example = "rabbit01")
    @field:NotBlank(message = "아이디를 입력해주세요.")
    val loginId: String?,

    @field:Schema(example = "abcd1234!")
    @field:NotBlank(message = "비밀번호를 입력해주세요.")
    val password: String?,
)

/**
 * 로그인·재발급 응답. Refresh 토큰은 여기 없고 HttpOnly 쿠키(refresh_token)로만 내려간다.
 * status 는 ACTIVE (탈퇴한 회원은 로그인할 수 없다)
 */
data class TokenResponse(
    val accessToken: String,
    val tokenType: String,
    /** Access 토큰 유효시간(초) */
    val expiresIn: Long,
    val status: MemberStatus,
    val nickname: String,
)
