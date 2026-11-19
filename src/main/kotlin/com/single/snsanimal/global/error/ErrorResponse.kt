package com.single.snsanimal.global.error

/**
 * 공통 에러 응답 { "code": "MEMBER_001", "message": "이미 사용 중인 이메일입니다." }
 *
 * Kotlin data class = Java record 와 비슷. 생성자, getter, equals/hashCode/toString 이 자동으로 생김.
 * Java 에서는 new ErrorResponse(code, message), response.getCode() 로 사용.
 */
data class ErrorResponse(
    val code: String,
    val message: String,
)
