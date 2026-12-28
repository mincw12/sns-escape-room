package com.single.snsanimal.admin.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/**
 * 채팅방 하나 (관리자 채팅방 관리, V26). 숨긴 방도 보인다.
 * kind = STAGE / PLAYING / CUSTOM / REVIEW, access = STARTED / FINISHED / ANYONE (단계 방은 null), posts = 지우지 않은 글 수
 */
data class AdminChatRoomResponse(
    val id: Long,
    val themeId: Long,
    val themeTitle: String,
    val kind: String,
    /** 화면에 보이는 이름 ('3단계', '함께 푸는 방', 관리자 방 이름, '1부 후기' · '후기') */
    val name: String,
    val access: String?,
    val hidden: Boolean,
    val posts: Long,
)

/** 관리자 방 만들기 */
data class AdminChatRoomCreateRequest(
    @field:NotNull(message = "테마를 골라 주세요.")
    val themeId: Long?,
    @field:Schema(example = "자유 수다방")
    @field:NotBlank(message = "방 이름을 입력해 주세요.")
    @field:Size(max = 30, message = "방 이름은 30자까지 적을 수 있습니다.")
    val name: String?,
    @field:Schema(example = "STARTED", description = "STARTED (테마를 시작한 사람) / FINISHED (끝낸 사람) / ANYONE (튜토리얼을 깬 누구나)")
    @field:NotNull(message = "입장 조건을 골라 주세요.")
    @field:Pattern(regexp = "STARTED|FINISHED|ANYONE", message = "입장 조건은 STARTED · FINISHED · ANYONE 중 하나입니다.")
    val access: String?,
)

/**
 * 채팅방 바꾸기: 보낸 것만 바꾼다. name · access 는 관리자 방만 (다른 방이면 ADMIN_025), hidden 은 모든 방
 */
data class AdminChatRoomUpdateRequest(
    @field:Size(max = 30, message = "방 이름은 30자까지 적을 수 있습니다.")
    val name: String?,
    @field:Pattern(regexp = "STARTED|FINISHED|ANYONE", message = "입장 조건은 STARTED · FINISHED · ANYONE 중 하나입니다.")
    val access: String?,
    val hidden: Boolean?,
)
