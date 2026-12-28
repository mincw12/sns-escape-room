package com.single.snsanimal.escape.dto

import com.single.snsanimal.escape.ThemeKind
import com.single.snsanimal.stage.StageType

/** 방탈출 목록 화면 한 번에 (PLAN.md 6-4). featuredThemeId = 맨 위 큰 자리 */
data class EscapeThemesResponse(
    val featuredThemeId: Long?,
    val themes: List<EscapeThemeResponse>,
)

data class EscapeThemeResponse @JvmOverloads constructor(
    val id: Long,
    val slug: String,
    /** ESCAPE 방탈출 (parts) / MYSTERY 머더 미스터리 (parts 는 비고 mysteryCaseId 로 시작한다) */
    val kind: ThemeKind,
    /** 머더 미스터리 테마의 사건 (없거나 방탈출이면 null) */
    val mysteryCaseId: Long?,
    val title: String,
    val genre: String,
    /** 1~4 (★ 개수) */
    val difficulty: Int,
    val description: String,
    /** 몇 부작 (아직 없는 부도 '준비 중' 으로 parts 에 들어 있다) */
    val plannedParts: Int,
    val parts: List<EscapePartResponse>,
    /** 머더 미스터리: 이 사건에서 본 엔딩 수 / 전체 엔딩 수 (시작할 수 없거나 엔딩이 없으면 null) */
    val mysteryEndingsCollected: Int? = null,
    val mysteryEndingsTotal: Int? = null,
    /** 퍼즐 테마의 이 회원이 시작할 수 있는 묶음 (없거나 공개 전이면 null — '준비 중') */
    val puzzleSetId: Long? = null,
) {
    /** 관리자가 올린 표지 그림 주소 (V27, ?v= 는 바꾼 때). 없으면 null — 화면의 기본 그림 */
    var coverUrl: String? = null
}

/**
 * 부 하나. 공개되지 않은 부(OPEN 이 아님)는 subtitle · description · stages 를 비운다 (스포일러 방지).
 * - status: OPEN 들어갈 수 있음 / COMING_SOON 준비 중 / NEED_PREVIOUS 공개됐지만 앞 부를 깨야 열림
 * - action: CONTINUE 지금 방으로 (/room) / REVIEW 다 깸 → 후기 채팅방 / NONE 할 수 있는 것 없음
 */
data class EscapePartResponse @JvmOverloads constructor(
    val partNo: Int,
    val subtitle: String?,
    val description: String?,
    val status: PartStatus,
    val stages: List<EscapeStageResponse>,
    val escapedCount: Int,
    /** 지금 있는 방 번호 (그 부에 진행 중인 방이 없으면 null) */
    val currentStageNo: Int?,
    val action: PartAction,
    /** 머더 미스터리 사건이 붙은 부 (V29, 열세 시 2부): 사건 id — 화면이 /mystery/{id} 로. 방 묶음 부는 null */
    val mysteryCaseId: Long? = null,
    /** 사건이 붙은 부에서 진행 중인 판이 있는지 ('이어서 하기' / '시작하기') */
    val playing: Boolean = false,
)

/**
 * 단계 칸 하나 (1~7단계). 아직 못 간 방(LOCKED)은 종류도 비운다 — 방은 'N단계'로만 부른다 (PLAN.md 5-1)
 */
data class EscapeStageResponse(
    val stageNo: Int,
    val state: StageState,
    val stageType: StageType?,
    /** 관리자가 고치는 중 (V16). 목록에 '준비 중'으로 보인다 */
    val preparing: Boolean,
    /** 준비 중이라 이 회원은 들어가도 막힌다 (일반 회원). 관리자 · 테스트 계정은 준비 중이어도 false (미리 보기) */
    val closed: Boolean,
)

enum class PartStatus { OPEN, COMING_SOON, NEED_PREVIOUS }

enum class PartAction { CONTINUE, REVIEW, NONE }

enum class StageState { DONE, NOW, LOCKED }
