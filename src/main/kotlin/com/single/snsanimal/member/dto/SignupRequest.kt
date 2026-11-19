package com.single.snsanimal.member.dto

import com.single.snsanimal.auth.RecoveryQuestion
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/**
 * 회원가입 요청. 형식 검사만 여기서 하고, 규칙 검사(예약어·금칙어·비밀번호에 아이디 포함·이메일 인증 여부)는 서비스에서 한다.
 * 자기소개(bio)는 가입 폼에서 받지 않는다 (프로필은 성향 테스트 후 생성).
 *
 * [Kotlin 포인트]
 * 1. `@field:` → 검증 어노테이션을 생성자 파라미터가 아니라 "필드"에 붙이라는 뜻.
 *    빼먹으면 @Valid 가 아무것도 검사하지 않음 (Kotlin + Bean Validation 에서 제일 흔한 실수).
 * 2. `String?` (nullable) → 클라이언트가 필드를 빼고 보내도 JSON 변환은 통과시키고,
 *    @NotBlank 가 "아이디를 입력해주세요" 같은 우리 에러 메시지로 응답하게 하기 위함.
 * 3. `@field:Schema(example = ...)` → Swagger "Try it out" 기본값.
 */
data class SignupRequest(
    @field:Schema(example = "rabbit01", description = "4~20자, 영문으로 시작, 영문·숫자만 (소문자로 저장)")
    @field:NotBlank(message = "아이디를 입력해주세요.")
    @field:Pattern(regexp = LOGIN_ID_REGEX, message = "아이디는 영문으로 시작하는 4~20자의 영문·숫자만 사용할 수 있습니다.")
    val loginId: String?,

    @field:Schema(example = "rabbit01@test.com", description = "이메일 인증을 먼저 완료해야 한다")
    @field:NotBlank(message = "이메일을 입력해주세요.")
    @field:Email(message = "이메일 형식이 올바르지 않습니다.")
    @field:Size(max = 100, message = "이메일은 100자 이하로 입력해주세요.")
    val email: String?,

    @field:Schema(example = "abcd1234!", description = "8~20자, 영문·숫자·특수문자 각 1개 이상, 공백 불가, 아이디 포함 불가")
    @field:NotBlank(message = "비밀번호를 입력해주세요.")
    @field:Pattern(regexp = PASSWORD_REGEX, message = "비밀번호는 8~20자, 영문·숫자·특수문자를 각각 1개 이상 포함하고 공백이 없어야 합니다.")
    val password: String?,

    @field:Schema(example = "abcd1234!")
    @field:NotBlank(message = "비밀번호 확인을 입력해주세요.")
    val passwordConfirm: String?,

    @field:Schema(example = "토끼좋아", description = "2~10자, 한글·영문·숫자만")
    @field:NotBlank(message = "닉네임을 입력해주세요.")
    @field:Pattern(regexp = NICKNAME_REGEX, message = "닉네임은 2~10자의 한글·영문·숫자만 사용할 수 있습니다.")
    val nickname: String?,

    @field:Schema(example = "FIRST_PET", description = "GET /api/auth/recovery-questions 목록 중 하나의 code")
    @field:NotNull(message = "비밀 질문을 선택해주세요.")
    val recoveryQuestion: RecoveryQuestion?,

    @field:Schema(example = "초코", description = "아이디·비밀번호 찾기에 사용. 공백·대소문자는 구분하지 않음")
    @field:NotBlank(message = "비밀 질문의 답을 입력해주세요.")
    @field:Size(max = 30, message = "비밀 질문의 답은 30자 이하로 입력해주세요.")
    val recoveryAnswer: String?,
) {
    // companion object = Java 의 static 멤버 모음. const val = static final 상수
    companion object {
        /** 대문자 입력도 허용하고 서버에서 소문자로 바꿔 저장한다 */
        const val LOGIN_ID_REGEX = "^[A-Za-z][A-Za-z0-9]{3,19}$"
        const val PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s])\\S{8,20}$"
        const val NICKNAME_REGEX = "^[가-힣A-Za-z0-9]{2,10}$"
    }
}
