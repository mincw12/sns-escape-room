package com.single.snsanimal.auth.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

// Kotlin 은 한 파일에 클래스를 여러 개 둘 수 있다. 작은 DTO 묶음은 이렇게 한 파일로 관리한다.

/** 인증번호 발급 요청 */
data class EmailVerificationRequest(
    @field:Schema(example = "rabbit01@test.com")
    @field:NotBlank(message = "이메일을 입력해주세요.")
    @field:Email(message = "이메일 형식이 올바르지 않습니다.")
    @field:Size(max = 100, message = "이메일은 100자 이하로 입력해주세요.")
    val email: String?,
)

/**
 * 인증번호 발급 응답. 로컬 데모(prod 가 아님)는 메일을 보내지 않으므로 code 를 담아 화면에 표시한다.
 * 운영(prod)은 메일로만 보내고 code = null (CLAUDE_REVIEW P0-3).
 * 데모 방식은 가입 전용이라 가능하다 — 계정 찾기에 쓰면 남의 계정을 가로챌 수 있다.
 */
data class EmailVerificationIssueResponse(
    val email: String,
    /** 데모에서만 값이 있다. 운영은 null */
    val code: String?,
    val expiresAt: LocalDateTime,
    /** 화면 타이머용. 브라우저 시간대와 상관없이 남은 시간을 표시할 수 있게 초 단위로 함께 준다 */
    val expiresInSeconds: Long,
)

/** 인증번호 확인 요청 */
data class EmailVerifyRequest(
    @field:Schema(example = "rabbit01@test.com")
    @field:NotBlank(message = "이메일을 입력해주세요.")
    @field:Email(message = "이메일 형식이 올바르지 않습니다.")
    val email: String?,

    @field:Schema(example = "123456")
    @field:NotBlank(message = "인증번호를 입력해주세요.")
    @field:Pattern(regexp = "^\\d{6}$", message = "인증번호는 숫자 6자리입니다.")
    val code: String?,
)

/** 비밀 질문 목록 응답 항목 { "code": "FIRST_PET", "text": "처음 키운 반려동물의 이름은?" } */
data class RecoveryQuestionResponse(
    val code: String,
    val text: String,
)
