package com.single.snsanimal.achievement.dto

import com.single.snsanimal.achievement.Achievement
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import java.time.LocalDateTime

/** 내 업적 창: 얻은 수 / 전체 수 + 모든 업적 (화면에 보일 순서) + 지금 칭호 (없으면 null) */
data class AchievementsResponse(
    val earnedCount: Int,
    val total: Int,
    val items: List<AchievementResponse>,
    /** 지금 칭호로 쓰는 업적의 code */
    val titleCode: String?,
    /** 지금 칭호 이름 (닉네임 옆에 보이는 글) */
    val title: String?,
)

/** 칭호 고르기: 얻은 업적의 code */
data class TitleRequest(
    @field:Schema(example = "FIRST_STEP")
    @field:NotBlank
    val code: String?,
)

/**
 * 업적 하나. 숨은 업적을 아직 못 얻었으면 code = null, title = "???", description = 안내 문구 (조건을 감춘다)
 */
data class AchievementResponse(
    val code: String?,
    val category: Achievement.Category,
    /** 분류 이름 ("진행" / "소통" / "숨은 업적") */
    val categoryLabel: String,
    val title: String,
    val description: String,
    val hidden: Boolean,
    val earned: Boolean,
    /** 얻은 시각. 못 얻었으면 null */
    val earnedAt: LocalDateTime?,
    /**
     * 진행도 (예: 댓글 7 / 10). 숫자로 셀 수 있는 업적을 아직 못 얻었을 때만 있다.
     * 얻었거나, 0 아니면 1 인 업적이거나, 못 얻은 숨은 업적이면 null
     */
    val progress: Int?,
    val goal: Int?,
)

/** 새로 얻은 업적 (토스트로 한 번 알린다) */
data class NewAchievementResponse(
    val code: String,
    val title: String,
)
