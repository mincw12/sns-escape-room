package com.single.snsanimal.admin.dto

import com.single.snsanimal.escape.ThemeKind
import com.single.snsanimal.stage.StageReward
import com.single.snsanimal.stage.StageType
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

/** 테마 관리 (/admin/themes): 테마 하나와 부 · 단계 (관리자에게는 공개 전 부의 이름표 · 소개도 보인다) */
data class AdminThemeResponse @JvmOverloads constructor(
    val id: Long,
    val slug: String,
    /** ESCAPE 방탈출 (parts) / MYSTERY 머더 미스터리 (parts 는 비고 mystery 에 사건 준비 정도) */
    val kind: ThemeKind,
    val title: String,
    val genre: String,
    val difficulty: Int,
    val description: String,
    val plannedParts: Int,
    val featured: Boolean,
    val displayOrder: Int,
    val parts: List<AdminThemePartResponse>,
    /** 머더 미스터리 테마의 사건 (아직 내용을 넣지 않았거나 방탈출이면 null) */
    val mystery: AdminMysteryCaseResponse?,
    /** 퍼즐 테마의 묶음 (아직 내용을 넣지 않았거나 다른 종류면 null) */
    val puzzle: AdminPuzzleSetResponse? = null,
) {
    /** 숨긴 테마 (V27) */
    var hidden: Boolean = false

    /** 표지 그림 주소 (없으면 null) */
    var coverUrl: String? = null
}

/** 부 하나. 아직 theme_part 행이 없는 부는 subtitle · description = null, released = false */
data class AdminThemePartResponse @JvmOverloads constructor(
    val partNo: Int,
    val subtitle: String?,
    val description: String?,
    val released: Boolean,
    val stages: List<AdminStageReadinessResponse>,
    /** 이 부에 붙은 머더 미스터리 사건 (V29, 열세 시 2부). 방 묶음 부면 null */
    val mystery: AdminMysteryCaseResponse? = null,
)

/**
 * 단계 하나의 콘텐츠 준비 정도 (값이 아니라 있는지 · 몇 개인지만 — 정답 · 진상은 내려주지 않는다).
 * questions = 바다거북 스프 예상 질문 수, rewardImage = 보상 그림(seq 0)이 있는지
 */
data class AdminStageReadinessResponse(
    val stageId: Long,
    val stageNo: Int,
    val stageType: StageType,
    val preparing: Boolean,
    val puzzle: Boolean,
    val answers: Int,
    val hints: Int,
    val images: Int,
    val dialogue: Boolean,
    val questions: Int,
    val reward: StageReward.Kind?,
    val rewardImage: Boolean,
)

/** 테마 정보 바꾸기. 보낸 값으로 통째로 바꾼다. featured = true 면 다른 테마의 대표는 꺼진다 */
data class AdminThemeRequest(
    @field:Schema(example = "예시 테마")
    @field:NotBlank
    @field:Size(max = 100)
    val title: String?,
    @field:Schema(example = "추리 · 퍼즐")
    @field:NotBlank
    @field:Size(max = 50)
    val genre: String?,
    @field:Schema(example = "3")
    @field:NotNull
    @field:Min(1)
    @field:Max(4)
    val difficulty: Int?,
    @field:Schema(example = "목록에 보이는 소개 (스포일러 없이)")
    @field:NotBlank
    @field:Size(max = 300)
    val description: String?,
    @field:Schema(example = "3")
    @field:NotNull
    @field:Min(1)
    @field:Max(20)
    val plannedParts: Int?,
    @field:NotNull
    val featured: Boolean?,
    @field:Schema(example = "1")
    @field:NotNull
    @field:Min(0)
    @field:Max(1000)
    val displayOrder: Int?,
)

/** 부 정보 바꾸기 (없으면 만든다). 이름표 · 소개는 공개 전에는 플레이어에게 내려가지 않는다 */
data class AdminThemePartRequest(
    @field:Schema(example = "첫 번째 이야기")
    @field:Size(max = 30)
    val subtitle: String?,
    @field:Schema(example = "부 소개")
    @field:Size(max = 300)
    val description: String?,
    @field:NotNull
    val released: Boolean?,
)

/** 체험 시작: 이 방부터 */
data class AdminPreviewStartRequest(
    @field:Schema(example = "1")
    @field:NotNull
    val stageId: Long?,
)

/** 테마 숨기기 · 보이기 (V27) */
data class AdminThemeHiddenRequest(
    @field:jakarta.validation.constraints.NotNull val hidden: Boolean?,
)
