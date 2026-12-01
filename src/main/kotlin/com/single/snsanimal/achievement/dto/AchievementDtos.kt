package com.single.snsanimal.achievement.dto

import com.single.snsanimal.achievement.Achievement
import java.time.LocalDateTime

/** 내 업적 창: 얻은 수 / 전체 수 + 모든 업적 (화면에 보일 순서) */
data class AchievementsResponse(
    val earnedCount: Int,
    val total: Int,
    val items: List<AchievementResponse>,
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
)

/** 새로 얻은 업적 (토스트로 한 번 알린다) */
data class NewAchievementResponse(
    val code: String,
    val title: String,
)
