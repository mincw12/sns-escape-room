package com.single.snsanimal.admin.dto

import com.single.snsanimal.escape.ThemeKind
import com.single.snsanimal.mystery.EndingKind
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/**
 * 머더 미스터리 사건 내용 통째로 넣기 (PLAN.md 6-5 ③). 보낸 내용으로 사건을 바꾸고, 그 사건의 플레이 기록은 지운다
 * (행동 기록이 옛 인물 · 단서 번호를 가리키므로). 공개 중인 사건은 바꿀 수 없다 (ADMIN_021).
 *
 * 서로 가리킬 때는 key 를 쓴다 (사건 안에서 종류마다 겹치지 않는 짧은 이름, 예: "npc-a", "clue-3").
 * 단계 번호는 stages 의 순서 (1 부터), 마지막 단계가 범인 지목.
 */
data class AdminMysteryContentRequest(
    @field:Schema(example = "예시 사건")
    @field:NotBlank @field:Size(max = 100)
    val title: String?,
    @field:Schema(description = "시작할 때 보이는 글. 줄마다 한 문단", example = "첫 문단\n둘째 문단")
    @field:NotBlank @field:Size(max = 5000)
    val intro: String?,
    @field:Schema(description = "현장 보고를 하는 사람", example = "조수")
    @field:NotBlank @field:Size(max = 30)
    val reporterName: String?,
    @field:Schema(description = "그곳에 더 볼 게 없을 때의 보고", example = "더 볼 건 없어요.")
    @field:NotBlank @field:Size(max = 500)
    val nothingLine: String?,
    @field:NotEmpty @field:Size(max = 30) @field:Valid
    val npcs: List<NpcInput>?,
    @field:Size(max = 200) @field:Valid
    val clues: List<ClueInput>?,
    @field:Size(max = 300) @field:Valid
    val questions: List<QuestionInput>?,
    @field:Size(max = 2000) @field:Valid
    val dialogues: List<DialogueInput>?,
    @field:NotEmpty @field:Size(max = 10) @field:Valid
    val stages: List<StageInput>?,
    @field:Size(max = 50) @field:Valid
    val endings: List<EndingInput>?,
) {
    data class NpcInput(
        @field:NotBlank @field:Size(max = 30) @field:Pattern(regexp = KEY) val key: String?,
        @field:NotBlank @field:Size(max = 30) val name: String?,
        @field:Size(max = 100) val role: String?,
        @field:Schema(description = "준비되지 않은 질문 · 증거에 하는 말")
        @field:NotBlank @field:Size(max = 500) val defaultLine: String?,
    )

    /**
     * kind: INITIAL 처음부터 수첩에 있다 / FOUND 현장 보고로 찾는다 (location 필수) /
     * STATEMENT 대화를 수첩에 적어야 생긴다 (dialogues 의 noteClue 로 가리킨다, 목록에는 안 보인다)
     */
    data class ClueInput(
        @field:NotBlank @field:Size(max = 30) @field:Pattern(regexp = KEY) val key: String?,
        @field:NotNull val kind: ClueKind?,
        @field:NotBlank @field:Size(max = 50) val name: String?,
        @field:NotBlank @field:Size(max = 2000) val body: String?,
        @field:Size(max = 50) val location: String?,
        @field:Size(max = 500) val reportLine: String?,
        @field:Min(1) @field:Max(10) val opensAtStage: Int?,
    )

    enum class ClueKind { INITIAL, FOUND, STATEMENT }

    data class QuestionInput(
        @field:NotBlank @field:Size(max = 30) @field:Pattern(regexp = KEY) val key: String?,
        @field:NotBlank @field:Size(max = 200) val text: String?,
        @field:Min(1) @field:Max(10) val opensAtStage: Int?,
        @field:Schema(description = "직접 묻기 열쇠 낱말 (하나에 20자, 5개까지)", example = "[\"열쇠\"]")
        @field:NotEmpty @field:Size(max = 5) val keywords: List<String>?,
    )

    /** 인물이 질문(question) 또는 증거(clue) 하나에 하는 말. noteClue: 이 말을 수첩에 적으면 생기는 단서 */
    data class DialogueInput(
        @field:NotBlank val npc: String?,
        val question: String?,
        val clue: String?,
        @field:Min(1) @field:Max(10) val opensAtStage: Int?,
        @field:NotBlank @field:Size(max = 1000) val line: String?,
        val noteClue: String?,
    )

    /** evidence: 증거로 인정하는 단서 key (evidenceCount 개 이상) */
    data class StageInput(
        @field:NotBlank @field:Size(max = 50) val title: String?,
        @field:NotBlank @field:Size(max = 200) val question: String?,
        val multiple: Boolean?,
        @field:Min(0) @field:Max(10) val evidenceCount: Int?,
        @field:Size(max = 500) val solvedLine: String?,
        @field:NotEmpty @field:Size(max = 20) @field:Valid val options: List<OptionInput>?,
        @field:Size(max = 50) val evidence: List<String>?,
    )

    data class OptionInput(
        @field:NotBlank @field:Size(max = 30) @field:Pattern(regexp = KEY) val key: String?,
        @field:NotBlank @field:Size(max = 100) val label: String?,
        val correct: Boolean?,
    )

    /** option: 마지막 단계의 고를 것 key (그 사람을 지목했을 때만의 엔딩). 없으면 그 종류의 기본 엔딩 */
    data class EndingInput(
        @field:NotNull val kind: EndingKind?,
        val option: String?,
        @field:NotBlank @field:Size(max = 50) val title: String?,
        @field:NotBlank @field:Size(max = 5000) val body: String?,
    )

    companion object {
        /** key: 영문 · 숫자 · - · _ */
        const val KEY = "^[A-Za-z0-9_-]+$"
    }
}

/** 공개 · 비공개 */
data class AdminMysteryReleaseRequest(
    @field:NotNull val released: Boolean?,
)

/**
 * 사건 준비 정도 (개수만 — 정답 · 대사 값은 내려주지 않는다).
 * plays = 지금까지 시작한 판 수 (내용을 바꾸면 지워진다)
 */
data class AdminMysteryCaseResponse(
    val caseId: Long,
    val title: String,
    val released: Boolean,
    val stages: Int,
    val npcs: Int,
    val clues: Int,
    val questions: Int,
    val dialogues: Int,
    val endings: Int,
    val plays: Int,
)

/** 내용 넣기 결과: 준비 정도 + 지운 판 수 */
data class AdminMysteryContentResponse(
    val mystery: AdminMysteryCaseResponse,
    val deletedPlays: Int,
)

/** 새 테마. slug = 주소용 영문 이름 (겹치면 ADMIN_019) */
data class AdminThemeCreateRequest(
    @field:Schema(example = "example-theme")
    @field:NotBlank @field:Size(max = 50) @field:Pattern(regexp = "^[a-z0-9-]+$")
    val slug: String?,
    @field:NotNull
    val kind: ThemeKind?,
    @field:Schema(example = "예시 테마")
    @field:NotBlank @field:Size(max = 100)
    val title: String?,
    @field:NotBlank @field:Size(max = 50)
    val genre: String?,
    @field:NotNull @field:Min(1) @field:Max(4)
    val difficulty: Int?,
    @field:NotBlank @field:Size(max = 300)
    val description: String?,
)
