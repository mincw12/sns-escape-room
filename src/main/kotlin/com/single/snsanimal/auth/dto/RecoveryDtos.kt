package com.single.snsanimal.auth.dto

import com.single.snsanimal.member.dto.SignupRequest
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

// 아이디·비밀번호 찾기 (비밀 질문). 흐름: 내 비밀 질문 보기 → 답 + (아이디 찾기 | 새 비밀번호)
// 메일을 보내지 않으므로 이메일만으로는 본인 확인이 안 된다. 비밀 질문의 답이 본인 확인이다.

/** 내 비밀 질문 보기. loginId 를 보내면 (비밀번호 찾기) 아이디와 이메일이 같은 회원이어야 한다 */
data class RecoveryQuestionLookupRequest(
    @field:Schema(example = "rabbit01@test.com")
    @field:NotBlank(message = "이메일을 입력해주세요.")
    @field:Email(message = "이메일 형식이 올바르지 않습니다.")
    @field:Size(max = 100, message = "이메일은 100자 이하로 입력해주세요.")
    val email: String?,

    @field:Schema(example = "rabbit01", description = "비밀번호 찾기일 때만 보낸다. 아이디 찾기는 비운다")
    @field:Size(max = 20, message = "아이디는 20자 이하로 입력해주세요.")
    val loginId: String? = null,
)

/** 아이디 찾기: 이메일 + 비밀 질문의 답 */
data class FindLoginIdRequest(
    @field:Schema(example = "rabbit01@test.com")
    @field:NotBlank(message = "이메일을 입력해주세요.")
    @field:Email(message = "이메일 형식이 올바르지 않습니다.")
    @field:Size(max = 100, message = "이메일은 100자 이하로 입력해주세요.")
    val email: String?,

    @field:Schema(example = "초코", description = "공백·대소문자는 구분하지 않음")
    @field:NotBlank(message = "비밀 질문의 답을 입력해주세요.")
    @field:Size(max = 30, message = "비밀 질문의 답은 30자 이하로 입력해주세요.")
    val answer: String?,
)

data class FindLoginIdResponse(
    val loginId: String,
)

/** 비밀번호 재설정: 아이디 + 이메일 + 비밀 질문의 답 + 새 비밀번호 (가입과 같은 규칙) */
data class ResetPasswordRequest(
    @field:Schema(example = "rabbit01")
    @field:NotBlank(message = "아이디를 입력해주세요.")
    @field:Size(max = 20, message = "아이디는 20자 이하로 입력해주세요.")
    val loginId: String?,

    @field:Schema(example = "rabbit01@test.com")
    @field:NotBlank(message = "이메일을 입력해주세요.")
    @field:Email(message = "이메일 형식이 올바르지 않습니다.")
    @field:Size(max = 100, message = "이메일은 100자 이하로 입력해주세요.")
    val email: String?,

    @field:Schema(example = "초코")
    @field:NotBlank(message = "비밀 질문의 답을 입력해주세요.")
    @field:Size(max = 30, message = "비밀 질문의 답은 30자 이하로 입력해주세요.")
    val answer: String?,

    @field:Schema(example = "efgh5678!", description = "8~20자, 영문·숫자·특수문자 각 1개 이상, 공백 불가, 아이디 포함 불가")
    @field:NotBlank(message = "새 비밀번호를 입력해주세요.")
    @field:Pattern(regexp = SignupRequest.PASSWORD_REGEX, message = "비밀번호는 8~20자, 영문·숫자·특수문자를 각각 1개 이상 포함하고 공백이 없어야 합니다.")
    val newPassword: String?,

    @field:Schema(example = "efgh5678!")
    @field:NotBlank(message = "비밀번호 확인을 입력해주세요.")
    val newPasswordConfirm: String?,
)
