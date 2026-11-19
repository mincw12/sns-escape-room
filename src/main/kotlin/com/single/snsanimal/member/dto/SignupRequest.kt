package com.single.snsanimal.member.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/**
 * 회원가입 요청.
 *
 * [Kotlin 포인트]
 * 1. `@field:` → 검증 어노테이션을 생성자 파라미터가 아니라 "필드"에 붙이라는 뜻.
 *    빼먹으면 @Valid 가 아무것도 검사하지 않음 (Kotlin + Bean Validation 에서 제일 흔한 실수).
 * 2. `String?` (nullable) → 클라이언트가 필드를 빼고 보내도 JSON 변환은 통과시키고,
 *    @NotBlank 가 "이메일을 입력해주세요" 같은 우리 에러 메시지로 응답하게 하기 위함.
 *    `String` 으로 두면 필드 누락 시 Jackson 단계에서 실패해서 메시지를 제어할 수 없음.
 *
 * `@field:Schema(example = ...)` → Swagger 의 "Try it out" 기본값. 지정하지 않으면 Swagger 가
 * 필드마다 제각각 값을 만들어서 비밀번호/비밀번호 확인이 달라지는 등 기본값으로는 가입이 안 됨.
 */
data class SignupRequest(
    @field:Schema(example = "user1@test.com")
    @field:NotBlank(message = "이메일을 입력해주세요.")
    @field:Email(message = "이메일 형식이 올바르지 않습니다.")
    @field:Size(max = 100, message = "이메일은 100자 이하로 입력해주세요.")
    val email: String?,

    @field:Schema(example = "abcd1234!")
    @field:NotBlank(message = "비밀번호를 입력해주세요.")
    @field:Pattern(
        regexp = PASSWORD_REGEX,
        message = "비밀번호는 8~20자, 영문·숫자·특수문자를 각각 1개 이상 포함해야 합니다.",
    )
    val password: String?,

    @field:Schema(example = "abcd1234!")
    @field:NotBlank(message = "비밀번호 확인을 입력해주세요.")
    val passwordConfirm: String?,

    @field:Schema(example = "토끼좋아")
    @field:NotBlank(message = "닉네임을 입력해주세요.")
    @field:Pattern(
        regexp = NICKNAME_REGEX,
        message = "닉네임은 2~10자의 한글·영문·숫자만 사용할 수 있습니다.",
    )
    val nickname: String?,
) {
    // companion object = Java 의 static 멤버 모음. const val = static final 상수
    companion object {
        const val PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s])\\S{8,20}$"
        const val NICKNAME_REGEX = "^[가-힣A-Za-z0-9]{2,10}$"
    }
}
