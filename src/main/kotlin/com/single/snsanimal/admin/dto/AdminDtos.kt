package com.single.snsanimal.admin.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/**
 * 탈퇴 보관 항목. 삭제 판단에 필요한 값만 내려준다 (원래 이메일은 넣지 않음 — 필요 이상의 개인정보 노출 방지)
 */
data class WithdrawnMemberResponse(
    val id: Long,
    val memberId: Long,
    val loginId: String,
    val nickname: String,
    val withdrawnAt: LocalDateTime,
    /** 30일이 지나 삭제 가능한지 */
    val deletable: Boolean,
)

/** 페이지 응답 (Spring 의 Page 를 그대로 내보내면 내부 구조가 노출되고 형식이 버전마다 바뀌어서 직접 정의) */
data class PageResponse<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

data class DeleteWithdrawnMembersRequest(
    @field:Schema(example = "[1, 2, 3]")
    @field:NotEmpty(message = "삭제할 항목을 선택해주세요.")
    @field:Size(max = 100, message = "한 번에 100개까지 삭제할 수 있습니다.")
    val ids: List<Long>?,
)

data class DeleteResultResponse(
    val deletedCount: Int,
)
