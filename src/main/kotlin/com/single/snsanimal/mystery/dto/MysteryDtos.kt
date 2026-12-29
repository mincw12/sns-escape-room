package com.single.snsanimal.mystery.dto

import com.single.snsanimal.mystery.EndingKind
import com.single.snsanimal.mystery.EventKind
import com.single.snsanimal.mystery.PlaceState
import com.single.snsanimal.mystery.SessionStatus
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

/**
 * 머더 미스터리 한 판의 지금 모습 (PLAN.md 6-5). 지금까지 얻은 것만 담는다:
 * 아직 안 연 단계의 질문 · 고를 것, 못 찾은 단서, 안 들은 대사, 정답 여부(correct)는 담지 않는다.
 * 수첩에 적어서 생긴 단서도 담지 않는다 (어떤 말이 증거인지 드러나므로) — 메모(notes)로만 보인다.
 */
data class MysterySessionResponse(
    val sessionId: Long?,
    val caseId: Long,
    val title: String,
    /** 시작 글 (문단마다 한 줄) */
    val intro: List<String>,
    /** 현장 보고를 하는 사람 */
    val reporterName: String,
    val status: SessionStatus,
    val currentStage: Int,
    val elapsedMs: Long,
    val stages: List<MysteryStageResponse>,
    val npcs: List<MysteryNpcResponse>,
    /** 지금 물을 수 있는 질문 (직접 묻기는 화면이 열쇠 낱말로 이 중 하나를 고른다) */
    val questions: List<MysteryQuestionResponse>,
    /** 지금 살펴볼 수 있는 곳 */
    val locations: List<String>,
    /** 살펴볼 곳마다 상태 (locations 와 같은 순서) */
    val places: List<MysteryPlaceResponse>,
    /** 수첩의 단서 (처음부터 있던 것 + 현장에서 찾은 것) */
    val clues: List<MysteryClueResponse>,
    /** 수첩에 적어 둔 말 */
    val notes: List<MysteryNoteResponse>,
    /** 교신 기록 (행동 순서) */
    val log: List<MysteryLogEntry>,
    /** 끝났을 때만 */
    val ending: MysteryEndingResponse?,
    /** 증거 부족 뒤 마지막 추리를 다시 하는 중이거나 다시 했던 판 (이번 지목이 진짜 마지막) */
    val retried: Boolean,
    /** 테마 주소용 이름 — 화면이 표지 · 엔딩 장면 이미지(/img/{slug}.webp)를 찾는다. 없으면 null (그러데이션만) */
    val themeSlug: String? = null,
    /** 몇 단계부터 시작한 판인지 (보통 1, '마지막 단계부터 다시' 면 마지막 단계) */
    val startStage: Int = 1,
    /** 1대1 대화 방식 (V28, PLAN.md 6-8): 인물마다 questionIds 의 질문만 물을 수 있다 */
    val chatMode: Boolean = false,
    /** 모두에게 보낸 질문과 한꺼번에 온 답 (보내진 것만) */
    val broadcasts: List<MysteryBroadcastResponse> = emptyList(),
    /** 의심 메모 (사건에 없으면 null) */
    val memo: MysteryMemoResponse? = null,
    /** 칸 나눈 최종 지목 (사건에 없으면 null) */
    val accusation: MysteryAccusationResponse? = null,
    /** 히든 문제 (엔딩을 본 판에서만, 사건에 없으면 null) */
    val hidden: MysteryHiddenResponse? = null,
    /** 지금 볼 수 있는 사건 그림 (V30) */
    val images: List<MysteryImageResponse> = emptyList(),
    /** 이 사건에서 더 쓰는 뮤즈어 그림 (V31) — 그림 위 MUSE 겹치기에서 저장소 그림보다 먼저 */
    val icons: List<MysteryIconResponse> = emptyList(),
)

/** 모두에게 보낸 질문 하나와 답들 */
data class MysteryBroadcastResponse(val question: String, val replies: List<MysteryBroadcastReply>)

data class MysteryBroadcastReply(val speaker: String, val line: String)

/** 의심 메모: open = 지금 적을 수 있음(한 번), done = 적었거나 건너뜀, npcId = 적은 사람 (건너뛰면 null) */
data class MysteryMemoResponse(val open: Boolean, val done: Boolean, val npcId: Long?)

/**
 * 칸 나눈 최종 지목. open = 지목이 열림 (열리기 전에는 칸을 보내지 않는다), remainingToday = 오늘 남은 횟수 (서울 날짜),
 * lastScore = 마지막으로 낸 지목에서 맞은 칸 수 (어느 칸인지는 알리지 않는다)
 */
data class MysteryAccusationResponse(
    val open: Boolean,
    val title: String?,
    val slots: List<MysteryStageResponse>,
    val dailyAttempts: Int,
    val remainingToday: Int,
    val lastScore: Int?,
)

/**
 * 히든 문제. opened = 화면의 자리를 눌러 열었음 (열기 전에는 question 을 보내지 않는다), solved = 맞힘,
 * endingTitle · endingBody = 맞힌 뒤에만
 */
data class MysteryHiddenResponse(
    val opened: Boolean,
    val question: String?,
    val solved: Boolean,
    val endingTitle: String?,
    val endingBody: String?,
)

/**
 * 추리 단계. 지난 단계와 지금 단계만 question · options 가 있다 (다음 단계는 제목만).
 * conclusion: 맞힌 단계의 결론 (맞힌 사람에게만)
 */
data class MysteryStageResponse @JvmOverloads constructor(
    val stageNo: Int,
    val title: String,
    val solved: Boolean,
    val question: String?,
    val multiple: Boolean,
    /** 함께 낼 증거 수 */
    val evidenceCount: Int,
    val options: List<MysteryOptionResponse>,
    val conclusion: List<String>,
    /** 칸 나눈 지목에서 이 칸을 여는 단서를 아직 못 얻음 (V33) — options 를 비우고, 지목을 낼 수 없다 */
    val locked: Boolean = false,
)

data class MysteryOptionResponse(val id: Long, val label: String)

/**
 * questionIds: 1대1 대화 방식에서 이 인물에게 지금 물을 수 있는 질문 (V28, 아니면 비움).
 * changedQuestionIds · changedClueIds: 이미 물은 질문 · 보여 준 단서 중 지금 다시 하면 마지막과 다른 말이 나오는 것
 * (새 단서를 얻어 답이 바뀜 — 무슨 말인지는 보내지 않는다)
 */
data class MysteryNpcResponse @JvmOverloads constructor(
    val id: Long,
    val name: String,
    val role: String?,
    val questionIds: List<Long> = emptyList(),
    val changedQuestionIds: List<Long> = emptyList(),
    val changedClueIds: List<Long> = emptyList(),
)

data class MysteryQuestionResponse(val id: Long, val text: String, val keywords: List<String>)

data class MysteryClueResponse(val id: Long, val name: String, val body: String, val location: String?)

/** 수첩에 적은 말. id 로 증거를 보여 주거나 추리에 낸다 */
data class MysteryNoteResponse(val id: Long, val speaker: String, val line: String)

/**
 * 교신 기록 한 줄.
 * - REPORT: prompt = 살펴본 곳, speaker = 보고하는 사람, line = 보고
 * - QUESTION · EVIDENCE: prompt = 질문 / 보여 준 것, speaker = 인물, line = 대답. noted = 수첩에 적었는지
 * - DEDUCTION: prompt = 단계 제목, correct = 맞혔는지 (범인 지목 단계는 엔딩으로 대신해 null), line = 맞혔을 때의 보고
 * plain = 인물이 그 질문 · 증거에 따로 할 말이 없어 기본 말을 했다 (QUESTION · EVIDENCE 만. 화면이 흐리게 · 짧게 보여 준다).
 * 거짓말인지 같은 판정은 담지 않는다
 */
data class MysteryLogEntry @JvmOverloads constructor(
    val id: Long?,
    val kind: EventKind,
    val stageNo: Int,
    val prompt: String?,
    val speaker: String?,
    val line: String?,
    val correct: Boolean?,
    val noted: Boolean,
    val plain: Boolean = false,
    /** 이 행동으로 수첩에 들어간 단서 이름 (V28: 말 · 맞대 보기) */
    val gained: String? = null,
    /** 칸 나눈 지목: 맞은 칸 수 / 전체 칸 수 (V28) */
    val score: Int? = null,
    val total: Int? = null,
)

/**
 * 살펴볼 곳. state = 안 살펴봄 / 더 볼 게 있음 / 지금은 다 봄 (남은 단서 수 · 내용은 보내지 않는다).
 * fresh = 이번 단계에 새로 열렸고 아직 안 살펴본 곳 (살펴보면 꺼진다)
 */
data class MysteryPlaceResponse(val name: String, val state: PlaceState, val fresh: Boolean)

/**
 * 끝난 판의 엔딩. evidence = 마지막 지목에 낸 증거마다 인정됐는지 (범인을 맞혔을 때만. 누명이면 비운다 — 다음 판의 답이 되므로)
 * retried = 재도전해서 받은 엔딩, canRetry = 증거 부족이고 아직 재도전하지 않아 마지막 추리를 한 번 더 할 수 있다
 */
data class MysteryEndingResponse(
    val kind: EndingKind,
    val title: String?,
    val body: String?,
    val evidence: List<MysteryEvidenceVerdict>,
    val retried: Boolean,
    val canRetry: Boolean,
)

/** 엔딩 모음 (사건 하나): collected / total 과 엔딩마다 카드 */
data class MysteryEndingsResponse(
    val caseId: Long,
    val collected: Int,
    val total: Int,
    val endings: List<MysteryEndingCardResponse>,
)

/**
 * 엔딩 카드. 못 본 엔딩은 종류만 (title = null — 제목도 답의 실마리라 보내지 않는다).
 * retryOnly = 증거 부족 뒤 재도전으로만 얻었다 (모음에서는 똑같이 친다)
 */
data class MysteryEndingCardResponse(
    val id: Long,
    val kind: EndingKind,
    val title: String?,
    val got: Boolean,
    val gotAt: java.time.LocalDateTime?,
    val retryOnly: Boolean,
)

/** 마지막 지목에 낸 증거 하나: 단서 이름 또는 적은 말, 그리고 증거로 인정됐는지 */
data class MysteryEvidenceVerdict(val label: String, val accepted: Boolean)

/** 행동 결과: 이번 행동의 기록 한 줄(없으면 null) + 바뀐 판 전체 */
data class MysteryActionResponse(
    val entry: MysteryLogEntry?,
    val session: MysterySessionResponse,
)

data class MysteryReportRequest(
    @field:Schema(example = "창고")
    @field:NotBlank
    @field:Size(max = 50)
    val location: String?,
)

data class MysteryQuestionRequest(
    @field:NotNull val npcId: Long?,
    @field:NotNull val questionId: Long?,
)

/** clueId(수첩의 단서)와 noteId(수첩에 적은 말) 중 하나만 */
data class MysteryEvidenceRequest(
    @field:NotNull val npcId: Long?,
    val clueId: Long?,
    val noteId: Long?,
)

/** 교신 기록의 대화 한 줄(QUESTION · EVIDENCE)을 수첩에 적는다 */
data class MysteryNoteRequest(
    @field:NotNull val eventId: Long?,
)

/**
 * 지금 단계의 추리. 증거는 단서(clueIds) · 수첩에 적은 말(noteIds) · 모순 묶음(notePairs)을 합쳐 단계의 evidenceCount 칸.
 * notePairs 는 같은 인물의 적은 말 두 개씩 (한 묶음 = 한 칸)
 */
data class MysteryDeductionRequest(
    @field:NotEmpty
    @field:Size(max = 10)
    val optionIds: List<Long>?,
    @field:Size(max = 10)
    val clueIds: List<Long>?,
    @field:Size(max = 10)
    val noteIds: List<Long>?,
    @field:Size(max = 5)
    val notePairs: List<List<Long>>? = null,
)

/** 맞대 보기: 수첩의 단서 두 개 (V28) */
data class MysteryCompareRequest(
    @field:NotNull val clueA: Long?,
    @field:NotNull val clueB: Long?,
)

/** 의심 메모: 적을 사람 (null = 건너뜀, V28) */
data class MysteryMemoRequest(val npcId: Long?)

/** 칸 나눈 최종 지목: 칸 순서대로 하나씩 (V28) */
data class MysteryAccusationRequest(
    @field:NotEmpty @field:Size(max = 10) @field:jakarta.validation.Valid
    val slots: List<MysterySlotAnswer>?,
)

/** 칸 하나의 답: 고른 것(보기가 없는 칸은 비움)과 수첩의 단서 */
data class MysterySlotAnswer(
    @field:Size(max = 10) val optionIds: List<Long>? = null,
    @field:Size(max = 10) val clueIds: List<Long>? = null,
)

/** 히든 문제의 답 (V28) */
data class MysteryHiddenAnswerRequest(
    @field:NotBlank @field:Size(max = 100) val answer: String?,
)

data class MysteryElapsedRequest(
    @field:NotNull
    @field:Min(0)
    val elapsedMs: Long?,
)

/**
 * 그림 위에 사이트가 겹치는 것 (V30, 좌표는 그림 크기 대비 0~1). 그림에는 글자 · 시각을 그리지 않는다.
 * - TEXT: (x, y) 를 가운데로 text 를 쓴다. size = 그림 너비 대비 글자 크기 (없으면 화면 기본)
 * - HOTSPOT: (x, y) 왼쪽 위 · w × h 영역을 누르면 히든 문제를 연다 (진실 엔딩 뒤 그림에만). 화면에 표시하지 않는다
 * - MUSE (V31): (x, y) 를 가운데로 뮤즈어 한 줄 — text = "cat sleep:past" 처럼 그림 id 또는 id:past|future|ban 을 공백으로. size = 그림 너비 대비 타일 한 칸 크기
 * - TEXT 에 w · h 가 있으면 (V32): (x, y) 왼쪽 위 · w × h 상자 안에 어두운 글자로 (켜진 화면 같은 밝은 자리). 줄바꿈은 그대로 둔다
 * - CLOCK (V32): (x, y) 가운데 · size = 반지름 / 그림 너비인 바늘 시계. text = "3:00" (시:분), 뒤에 " 15" 처럼 숫자를 하나 더 적으면 그 시 자리에 흐리게 겹친다
 */
data class MysteryImageOverlay @JvmOverloads constructor(
    @field:jakarta.validation.constraints.NotBlank
    @field:jakarta.validation.constraints.Pattern(regexp = "TEXT|HOTSPOT|MUSE|CLOCK")
    val kind: String?,
    @field:jakarta.validation.constraints.NotNull @field:jakarta.validation.constraints.DecimalMin("0") @field:jakarta.validation.constraints.DecimalMax("1")
    val x: Double?,
    @field:jakarta.validation.constraints.NotNull @field:jakarta.validation.constraints.DecimalMin("0") @field:jakarta.validation.constraints.DecimalMax("1")
    val y: Double?,
    @field:jakarta.validation.constraints.DecimalMin("0") @field:jakarta.validation.constraints.DecimalMax("1")
    val w: Double? = null,
    @field:jakarta.validation.constraints.DecimalMin("0") @field:jakarta.validation.constraints.DecimalMax("1")
    val h: Double? = null,
    @field:Size(max = 200)
    val text: String? = null,
    @field:jakarta.validation.constraints.DecimalMin("0.01") @field:jakarta.validation.constraints.DecimalMax("0.5")
    val size: Double? = null,
)

/** 지금 볼 수 있는 사건 그림 (V30). 그림 주소는 화면이 판 API 로 만든다: .../sessions/{sessionId}/images/{id} */
data class MysteryImageResponse(
    val id: Long,
    val key: String,
    /** 보이는 때 — 화면이 놓을 자리를 정한다 (처음부터 = 사건 자료, 단서 = 수첩, 엔딩 · 히든 = 엔딩 장면) */
    val reveal: com.single.snsanimal.mystery.ImageReveal,
    /** 단서 그림이면 그 단서 id (수첩에서 단서 옆에 보인다) */
    val clueId: Long?,
    val alt: String,
    val overlays: List<MysteryImageOverlay>,
    /** 인물 그림(AVATAR, V32)이면 그 인물 이름 (뮤즈는 '뮤즈') — 화면이 말한 사람 이름으로 찾는다 */
    val speaker: String? = null,
)

/** 사건의 뮤즈어 그림 하나 (V31): id 와 64×64 선화 도형 (서버가 허용한 도형만, 화면도 한 번 더 거른다) */
data class MysteryIconResponse(val id: String, val svg: String)
