package com.single.snsanimal.admin.dto

import com.single.snsanimal.admin.AdminActionLog
import com.single.snsanimal.member.MemberRole
import com.single.snsanimal.member.MemberStatus
import com.single.snsanimal.member.SanctionType
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

// ---------- 회원 (PLAN.md 4장 관리자 페이지) ----------

/**
 * 관리자 회원 목록·상세의 한 사람. 비밀번호·비밀 질문은 담지 않고, 이메일은 일부를 가린다 (예: a***@gmail.com).
 * 진행: 지금 있는 단계 (모든 방을 탈출했으면 마지막으로 탈출한 단계, partCleared = true)
 */
data class AdminMemberResponse(
    val id: Long,
    val loginId: String,
    val nickname: String,
    val maskedEmail: String,
    val role: MemberRole,
    val status: MemberStatus,
    val createdAt: LocalDateTime,
    val lastLoginAt: LocalDateTime?,
    val partNo: Int?,
    val stageNo: Int?,
    val partCleared: Boolean,
    /** 지금 걸려 있는 제재 */
    val activeSanctions: List<SanctionResponse>,
    /** 끝났거나 해제된 제재까지 전부 (상세에서만, 목록에서는 빈 목록) */
    val sanctionHistory: List<SanctionResponse>,
)

data class SanctionResponse(
    val id: Long,
    val memberId: Long,
    val loginId: String,
    val nickname: String,
    val type: SanctionType,
    val reason: String,
    val startsAt: LocalDateTime,
    /** null = 영구 */
    val endsAt: LocalDateTime?,
    val adminNickname: String,
    val liftedAt: LocalDateTime?,
    val active: Boolean,
)

data class SanctionRequest(
    @field:Schema(example = "WRITE_BAN")
    @field:NotNull(message = "제재 종류를 골라 주세요.")
    val type: SanctionType?,
    /** 기간(일): 1, 7, 30. 비우면 영구 */
    @field:Schema(example = "7")
    val days: Int?,
    @field:Schema(example = "스포일러를 반복해서 올림")
    @field:NotBlank(message = "사유를 적어 주세요.")
    @field:Size(max = 300, message = "사유는 300자까지 적을 수 있습니다.")
    val reason: String?,
    /** 관리자 본인 비밀번호. 계정 정지·영구 제재일 때 필수 (토큰만 훔친 사람이 쓰지 못하게) */
    @field:Size(max = 100)
    val adminPassword: String?,
)

/** 강제 탈퇴: 사유와 관리자 본인 비밀번호 필수 */
data class ForceWithdrawRequest(
    @field:Schema(example = "광고 계정")
    @field:NotBlank(message = "사유를 적어 주세요.")
    @field:Size(max = 300, message = "사유는 300자까지 적을 수 있습니다.")
    val reason: String?,
    @field:NotBlank(message = "관리자 비밀번호를 입력해 주세요.")
    @field:Size(max = 100)
    val adminPassword: String?,
)

/** 제재 해제·강제 탈퇴·글 삭제의 사유. 강제 탈퇴는 필수, 나머지는 선택 */
data class AdminReasonRequest(
    @field:Schema(example = "오해로 건 제재")
    @field:Size(max = 300, message = "사유는 300자까지 적을 수 있습니다.")
    val reason: String?,
)

// ---------- 게시글 ----------

/** 관리자 게시글 목록: 숨김 글(진행 중에 쓰고 작성자가 깬 글)까지 모두. board = ALL / STAGE / REVIEW */
data class AdminPostResponse(
    val id: Long,
    val board: String,
    /** 채팅방 글이면 '테마 · 3단계' · '테마 · 1부 후기' · '테마 · 후기', 전체 게시판 글이면 null */
    val room: String?,
    val authorId: Long,
    val authorLoginId: String,
    val authorNickname: String,
    /** 제목 (전체 게시판 글만) */
    val title: String?,
    val content: String,
    val spoiler: Boolean,
    val createdAt: LocalDateTime,
    val editedAt: LocalDateTime?,
)

data class AdminCommentResponse(
    val id: Long,
    val postId: Long,
    val authorId: Long,
    val authorLoginId: String,
    val authorNickname: String,
    val content: String,
    val spoiler: Boolean,
    val createdAt: LocalDateTime,
)

// ---------- 작업 기록 ----------

data class AdminActionLogResponse(
    val id: Long,
    val adminNickname: String,
    val action: AdminActionLog.Action,
    val targetType: AdminActionLog.TargetType,
    val targetId: Long,
    val detail: String?,
    val createdAt: LocalDateTime,
)

// ---------- 통계 ----------

data class AdminStatsResponse(
    val members: MemberStats,
    val activity: ActivityStats,
    val stages: List<StageStats>,
    /** 부별 다 깬 사람 수 (부 번호 → 사람 수) */
    val partCleared: Map<Int, Long>,
)

data class MemberStats(
    /** 지금 활동 중인 회원 (탈퇴 제외) */
    val active: Long,
    val withdrawn: Long,
    val joinedToday: Long,
    val joinedLast7Days: Long,
    /** 지금 제재 중인 사람 (글쓰기 금지·계정 정지 합친 사람 수) */
    val sanctioned: Long,
)

data class ActivityStats(
    val postsToday: Long,
    val commentsToday: Long,
    /** 오늘 로그인한 사람 (마지막 로그인이 오늘) */
    val loggedInToday: Long,
)

data class StageStats(
    val stageId: Long,
    val partNo: Int,
    val stageNo: Int,
    /** 지금 이 단계를 푸는 중인 사람 (탈퇴 제외) */
    val inProgress: Long,
    val escaped: Long,
    val attempts: Long,
    val correctAttempts: Long,
    /** 들어와서 탈출하기까지 평균 (초). 탈출한 사람이 없으면 null */
    val averageSecondsToEscape: Long?,
)
