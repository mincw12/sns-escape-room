package com.single.snsanimal.admin.dto

import com.single.snsanimal.stage.ClockHand
import com.single.snsanimal.stage.StageReward
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/**
 * 방탈출 단계 하나의 콘텐츠 통째로 (PLAN.md 6-7). 이미지는 따로 (POST /api/admin/stages/{id}/images).
 * 빠진 칸(null · 빈 목록)은 '없음' 으로 바꾼다 — 보낸 내용이 그 단계의 전부다.
 * - 정답(answers)은 정답으로 인정하는 표기, filterWords 는 스포 필터에만 쓰는 낱말. 둘 다 저장할 때 정규화한다
 * - turtleSoup 은 바다거북 스프 단계에만 (그 단계에는 꼭), inscription 은 퍼즐 단계에만, 튜토리얼에는 dialogue 가 꼭
 */
data class StageContent(
    @field:Size(max = 5000) val puzzle: String? = null,
    @field:Size(max = 500) val question: String? = null,
    @field:Schema(description = "들어올 때 안내자의 말") @field:Size(max = 2000) val museIntro: String? = null,
    @field:Schema(description = "풀었을 때 안내자의 말") @field:Size(max = 2000) val museSolved: String? = null,
    @field:Size(max = 20) val hints: List<String>? = null,
    @field:Size(max = 50) val answers: List<String>? = null,
    @field:Size(max = 100) val filterWords: List<String>? = null,
    @field:Valid val answerBlanks: AnswerBlanks? = null,
    @field:Valid val turtleSoup: TurtleSoup? = null,
    @field:Valid @field:Size(max = 100) val dialogue: List<DialogueStepRequest>? = null,
    @field:Valid val reward: Reward? = null,
    @field:Size(max = 30) val words: List<Word>? = null,
    @field:Valid val inscription: InscriptionInput? = null,
) {
    /** 빈칸 정답: 문장의 {1}, {2} … 와 빈칸마다의 허용 표현 */
    data class AnswerBlanks(
        @field:NotBlank @field:Size(max = 500) val template: String?,
        val blanks: List<List<String>>?,
    )

    data class TurtleSoup(
        @field:NotBlank @field:Size(max = 5000) val truth: String?,
        val autocomplete: Boolean?,
        @field:Valid @field:Size(max = 300) val questions: List<ExpectedQuestionRequest>?,
    )

    /** CARD 는 바늘(hand)이 꼭, PICTURE 는 바늘 없이 */
    data class Reward(
        val kind: StageReward.Kind?,
        @field:NotBlank val name: String?,
        val hand: ClockHand?,
    )

    data class Word(val word: String?, val angle: Double?)

    /** 해독할 글과 해독문 (퍼즐 단계) */
    data class InscriptionInput(
        @field:NotBlank val text: String?,
        val reading: String?,
    )
}

/** 검사만 하기 결과: ok = 넣을 수 있는지, message = 안 되면 무엇이 틀렸는지, summary = 넣으면 어떻게 되는지 한 줄 */
data class ContentCheckResponse(val ok: Boolean, val message: String?, val summary: String?)

/**
 * 넣기 · 되돌리기 결과. summary = 무엇을 넣었는지 한 줄 (개수만), versionId = 남긴 버전,
 * resetPlays = 이어 할 수 없어 처음부터가 된 판 수 (머더 미스터리: 사라진 key 를 가리킨 판, 퍼즐: 4단계 지금 문제)
 */
data class ContentSaveResponse(val summary: String, val versionId: Long, val resetPlays: Int)

/** 버전 하나 (내용 값 없이). note = '넣기' · '되돌리기 (#n)' · '처음 기록' */
data class ContentVersionResponse(
    val id: Long,
    val createdAt: LocalDateTime,
    val adminNickname: String,
    val note: String,
    val size: Int,
)

/** 내려받기: 정답이 들어 있어서 요청마다 관리자 비밀번호를 다시 확인한다 */
data class ContentExportRequest(
    @field:NotBlank(message = "관리자 비밀번호를 입력해 주세요.") @field:Size(max = 100)
    val password: String?,
)
