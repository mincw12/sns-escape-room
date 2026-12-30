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
    @field:Schema(description = "1대1 대화 방식 (V28, PLAN.md 6-8): 인물마다 열린 말이 있는 질문만, 열쇠 낱말 없이 고른다")
    val chatMode: Boolean? = null,
    @field:Schema(description = "이 단서를 얻으면 의심 메모를 한 번 적는다 (단서 key)")
    val memoClue: String? = null,
    @field:Schema(description = "엔딩 뒤 히든 문제 (HIDDEN 단서가 열 때 수첩에 더해지고, HIDDEN 엔딩이 맞혔을 때)")
    @field:Valid
    val hidden: HiddenInput? = null,
    @field:Schema(description = "맞대 보기: 수첩의 두 단서 → 새 단서")
    @field:Size(max = 100) @field:Valid
    val combinations: List<CombinationInput>? = null,
    @field:Schema(description = "이 사건에서 더 쓰는 뮤즈어 그림 (V31) — 저장소 /img/inscription-icons.svg 에 없는 것. svg = 64×64 도형만 (path · circle · ellipse · line · polyline · polygon · rect), 색은 fill · stroke 에 #RGB(A) · none")
    @field:Size(max = 20) @field:Valid
    val icons: List<IconInput>? = null,
    @field:Schema(description = "스포 필터 낱말 (V35): 전체 게시판 · 함께 푸는 방 · 관리자 방에서 아직 안 끝낸 사람의 글에 건다. 낱말마다 2~50자, 50개까지", example = "[\"예시 낱말\"]")
    val spoilerWords: List<String>? = null,
) {
    data class HiddenInput(
        @field:NotBlank @field:Size(max = 500) val question: String?,
        @field:Schema(description = "허용 답 (띄어쓰기 · 끝 문장부호는 무시하고 비교)")
        @field:NotEmpty @field:Size(max = 20) val answers: List<String>?,
    )

    data class IconInput(
        @field:NotBlank @field:Pattern(regexp = "^[a-z_]{1,20}$") val id: String?,
        @field:NotBlank @field:Size(max = 4000) val svg: String?,
    )

    data class CombinationInput(
        @field:NotBlank val a: String?,
        @field:NotBlank val b: String?,
        /** 생기는 단서 key (GIVEN). 없으면 단서 없이 line 만 — 관련 있는 짝에 주는 짧은 추리 (V33) */
        val result: String?,
        @field:NotBlank @field:Size(max = 500) val line: String?,
    )

    data class NpcInput @JvmOverloads constructor(
        @field:NotBlank @field:Size(max = 30) @field:Pattern(regexp = KEY) val key: String?,
        @field:NotBlank @field:Size(max = 30) val name: String?,
        @field:Size(max = 100) val role: String?,
        @field:Schema(description = "준비되지 않은 질문 · 증거에 하는 말")
        @field:NotBlank @field:Size(max = 500) val defaultLine: String?,
        @field:Schema(description = "(V34) 기본 말을 더 — 보여 준 단서 · 물은 질문마다 defaultLine 과 이 줄들 중 하나가 나온다 (한 줄에 줄바꿈 없이)")
        @field:Size(max = 9) val defaultLines: List<@Size(max = 500) String>? = null,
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

    /**
     * (V28) GIVEN 말 · 맞대 보기 · 모두에게 보낸 질문으로 얻는다 (dialogues 의 gives · combinations 의 result 로 가리킨다, 수첩에 이름이 보인다) /
     * HIDDEN 히든 문제를 열면 수첩에 더해진다
     */
    enum class ClueKind { INITIAL, FOUND, STATEMENT, GIVEN, HIDDEN }

    /** broadcastClue (V28): 이 단서를 얻으면 모두에게 보내지는 질문 (플레이어가 고르지 않는다, 열쇠 낱말 없음) */
    data class QuestionInput @JvmOverloads constructor(
        @field:NotBlank @field:Size(max = 30) @field:Pattern(regexp = KEY) val key: String?,
        @field:NotBlank @field:Size(max = 200) val text: String?,
        @field:Min(1) @field:Max(10) val opensAtStage: Int?,
        @field:Schema(description = "직접 묻기 열쇠 낱말 (하나에 20자, 5개까지). 1대1 대화 방식 · 모두에게 보내는 질문은 비워도 된다", example = "[\"열쇠\"]")
        @field:Size(max = 5) val keywords: List<String>?,
        val broadcastClue: String? = null,
    )

    /**
     * 인물이 질문(question) 또는 증거(clue) 하나에 하는 말. noteClue: 이 말을 수첩에 적으면 생기는 단서.
     * (V28) gives: 이 말을 들으면 바로 수첩에 들어가는 GIVEN 단서 / requires: 이 말이 열리는 조건 — 단서 key 묶음들,
     * 묶음 안은 모두 · 묶음끼리는 하나만 (예: [["a","b"],["c"]] = a 와 b, 또는 c)
     */
    data class DialogueInput @JvmOverloads constructor(
        @field:NotBlank val npc: String?,
        val question: String?,
        val clue: String?,
        @field:Min(1) @field:Max(10) val opensAtStage: Int?,
        @field:NotBlank @field:Size(max = 1000) val line: String?,
        val noteClue: String?,
        val gives: String? = null,
        @field:Size(max = 10) val requires: List<List<String>>? = null,
    )

    /**
     * evidence: 증거로 인정하는 단서 key (evidenceCount 개 이상).
     * (V28) slots 가 있으면 칸 나눈 최종 지목 — 이 단계의 options · evidence 대신 칸마다 적고, 칸을 한 번에 낸다.
     * dailyAttempts(서울 날짜로 하루 횟수)가 필요하고, openClue 를 얻어야 열린다 (없으면 늘 열림). 틀리면 맞은 칸 수만 알린다
     */
    data class StageInput @JvmOverloads constructor(
        @field:NotBlank @field:Size(max = 50) val title: String?,
        @field:NotBlank @field:Size(max = 200) val question: String?,
        val multiple: Boolean?,
        @field:Min(0) @field:Max(10) val evidenceCount: Int?,
        @field:Size(max = 500) val solvedLine: String?,
        @field:Size(max = 20) @field:Valid val options: List<OptionInput>?,
        @field:Size(max = 50) val evidence: List<String>?,
        @field:Size(max = 10) @field:Valid val slots: List<SlotInput>? = null,
        val openClue: String? = null,
        @field:Min(1) @field:Max(20) val dailyAttempts: Int? = null,
    )

    /** 칸 하나: 보기(options, 없으면 증거만 내는 칸)와 함께 낼 증거 수 · 인정하는 단서 */
    data class SlotInput @JvmOverloads constructor(
        @field:NotBlank @field:Size(max = 200) val question: String?,
        val multiple: Boolean?,
        @field:Min(0) @field:Max(10) val evidenceCount: Int?,
        @field:Size(max = 20) @field:Valid val options: List<OptionInput>?,
        @field:Size(max = 50) val evidence: List<String>?,
        /** 이 칸의 보기 · 증거를 여는 단서 (V33, 둘째 칸부터). 얻기 전에는 칸 질문만 보이고 지목을 낼 수 없다 */
        val openClue: String? = null,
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

/**
 * 사건 그림 올리기의 정보 (V30, multipart 의 meta 부분 — JSON). key: 사건 안에서 하나 (같은 key 로 올리면 바꾼다).
 * reveal: ALWAYS · CLUE(clue = 단서 key 필수) · ENDING · HIDDEN · SOLVED. overlays: 그림 위에 사이트가 겹치는 글자 · 누르는 자리
 */
data class AdminMysteryImageRequest(
    @field:NotBlank @field:Size(max = 30) @field:Pattern(regexp = AdminMysteryContentRequest.KEY) val key: String?,
    @field:NotNull val reveal: com.single.snsanimal.mystery.ImageReveal?,
    @field:Size(max = 30) val clue: String? = null,
    @field:NotBlank @field:Size(max = 200) val alt: String?,
    @field:Size(max = 30) @field:Valid val overlays: List<com.single.snsanimal.mystery.dto.MysteryImageOverlay>? = null,
)

/** 사건 그림 하나 (관리자 목록, 데이터 없이). size = 바이트 */
data class AdminMysteryImageResponse(
    val id: Long,
    val key: String,
    val reveal: com.single.snsanimal.mystery.ImageReveal,
    val clue: String?,
    val alt: String,
    val overlays: List<com.single.snsanimal.mystery.dto.MysteryImageOverlay>,
    val size: Long,
)
