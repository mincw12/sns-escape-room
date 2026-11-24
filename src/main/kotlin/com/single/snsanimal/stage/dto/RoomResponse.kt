package com.single.snsanimal.stage.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/**
 * 지금 있는 방 (방탈출 화면용). 퍼즐 본문은 그 방에 있는 사람에게만 내려준다. 정답은 절대 담지 않는다.
 * 모든 방을 탈출했으면 stage, puzzle, attempts 모두 null.
 */
data class RoomResponse(
    val stage: StageResponse?,
    val puzzle: String?,
    val attempts: AttemptStatusResponse?,
)

/** 정답 시도 현황 (PLAN.md 5-3: 첫 시도부터 1시간 동안 최대 10번) */
data class AttemptStatusResponse(
    /** 한 구간에서 낼 수 있는 횟수 (10) */
    val max: Int,
    /** 지금 구간에서 남은 횟수 */
    val remaining: Int,
    /** 횟수가 다시 max 가 되는 시각. 열린 구간이 없으면(아직 안 냈거나 구간이 끝남) null */
    val resetAt: LocalDateTime?,
)

data class AnswerSubmitRequest(
    @field:Schema(example = "달빛")
    @field:NotBlank(message = "정답을 입력해주세요.")
    @field:Size(max = 100, message = "정답은 100자까지 입력할 수 있어요.")
    val answer: String?,
)

/**
 * 정답 제출 결과. 맞혔는지만 알려주고 정답 값은 담지 않는다.
 * - 틀림: correct = false, attempts = 남은 횟수
 * - 맞힘: correct = true, attempts = null, nextStage = 들어간 다음 방 (마지막 방이었으면 null)
 */
data class AnswerResultResponse(
    val correct: Boolean,
    val attempts: AttemptStatusResponse?,
    val nextStage: StageResponse?,
)
