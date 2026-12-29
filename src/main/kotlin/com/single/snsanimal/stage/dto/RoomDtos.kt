package com.single.snsanimal.stage.dto

import com.single.snsanimal.stage.Verdict
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/**
 * 지금 있는 방 (방탈출 화면용). 그 방에 있는 사람에게만 내려준다. 정답·진상·풀었을 때 대사는 담지 않는다.
 * 모든 방을 탈출했으면 stage 를 비롯한 값이 모두 null.
 */
data class RoomResponse(
    val stage: StageResponse?,
    /** 문제 글 */
    val puzzle: String?,
    /** 맞혀야 할 것 (없으면 null) */
    val question: String?,
    /** 뮤즈의 말: 방에 들어왔을 때 (없으면 null) */
    val museIntro: String?,
    val attempts: AttemptStatusResponse?,
    val hints: HintsResponse?,
    /** 이 방에 뮤즈와의 대화가 있는지 (있으면 /api/rooms/current/dialogue) */
    val hasDialogue: Boolean,
    /** 문제 글 아래에 보여 줄 이미지 (보여 주는 순서). 이미지 파일은 url 로 따로 받는다 */
    val images: List<RoomImageResponse>,
    /**
     * 빈칸 정답 문장 (빈칸 자리는 {1}, {2} …). 있으면 빈칸마다 입력칸을 두고 blanks 로 낸다. 없으면 answer 한 줄로 낸다.
     * 정답 값은 담겨 있지 않다
     */
    val answerTemplate: String?,
    /**
     * 7단계 메타 퍼즐: 확대한 그림 둘레에 놓는 단어 (그 방에 있을 때만, 없으면 빈 목록).
     * 화면은 밝은 모드에서만 그린다 (다크 모드에서는 렌더링하지 않는다, 명세 8-1)
     */
    val words: List<StageWordResponse>,
    /**
     * 석판에 새긴 해독할 글 (3·5단계): 묶음 → 줄(문장) → 그림 칸. 없는 방은 빈 목록.
     * 그림 id 와 모서리 표시만 담는다 (낱말 뜻 · 해독문 · 정답은 담지 않는다)
     */
    val inscription: List<List<List<InscriptionTileResponse>>>,
    /**
     * 준비 중인 방인지 (V16, 관리자가 고치는 중). 일반 회원에게는 stage 만 담고 나머지는 비운다 (화면은 '고치는 중' 안내만).
     * 관리자 · 테스트 계정은 내용이 그대로 오고 preparing = true (화면이 '준비 중 · 테스트 계정이라 보임' 띠를 단다)
     */
    val preparing: Boolean,
    /**
     * 숫자만 넣는 빈칸 번호 (answerTemplate 의 {n}). 그 빈칸의 허용 표현이 모두 숫자일 때 (예: "{1}시 {2}분").
     * 화면은 숫자 키패드 · 숫자만 입력으로 그린다. 정답 값은 담지 않는다
     */
    val numericBlanks: List<Int>,
) {
    companion object {
        @JvmStatic
        fun allCleared() = RoomResponse(null, null, null, null, null, null, false, listOf(), null, listOf(), listOf(), false, listOf())

        @JvmStatic
        fun preparing(stage: StageResponse) =
            RoomResponse(stage, null, null, null, null, null, false, listOf(), null, listOf(), listOf(), true, listOf())
    }
}

/**
 * 그림 칸 하나. icon = 그림 id (static/img/inscription-icons.svg 의 symbol "muse-{icon}"),
 * mark = 모서리 표시 "past"(↖ 왼쪽 위) / "future"(↗ 오른쪽 위) / "ban"(※ 왼쪽 아래) / null
 */
data class InscriptionTileResponse(
    val icon: String,
    val mark: String?,
)

/** 단어 하나: angle = 12시 0°, 시계방향. 화면이 시계판 바깥 고리에서 이 방향으로 놓는다 */
data class StageWordResponse(
    val word: String,
    val angle: Double,
)

/**
 * 방 이미지 한 장. 이미지 파일은 url (/api/rooms/current/images/{seq}) 로 받는다 — 로그인 토큰이 필요하므로
 * 화면은 fetch 로 받아 blob URL 로 보여 준다.
 */
data class RoomImageResponse(
    val seq: Int,
    /** 그림 설명 (alt) */
    val alt: String,
    val url: String,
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

/** 힌트: 연 것만 내용을 준다 */
data class HintsResponse(
    val total: Int,
    val opened: List<String>,
)

/**
 * 정답 제출. 빈칸 정답 방(방 응답의 answerTemplate 이 있음)은 blanks 에 빈칸 순서대로, 아니면 answer 한 줄로 낸다.
 * 비어 있으면 횟수를 깎지 않고 거절한다 (INVALID_INPUT)
 */
data class AnswerSubmitRequest(
    @field:Schema(example = "등불")
    @field:Size(max = 100, message = "정답은 100자까지 입력할 수 있어요.")
    val answer: String?,
    @field:Schema(example = "[\"여행객\", \"캠핑\", \"안내자\", \"지도\"]")
    @field:Size(max = 10)
    val blanks: List<String>?,
)

/**
 * 정답 제출 결과. 맞혔는지만 알려주고 정답 값은 담지 않는다.
 * - 틀림: correct = false, attempts = 남은 횟수
 * - 맞힘: correct = true, museSolved = 뮤즈의 말(풀었을 때), nextStage = 들어간 다음 방 (부의 마지막 방이었으면 null),
 *         reward = 보관함에 들어간 보상 (보상이 없는 방이면 null),
 *         truth = 바다거북 스프의 진상 (1부 작업명세 2-3: 맞히면 공개) 또는 퍼즐 방(3·5단계)의 해독문. 없으면 null.
 *         진상은 맞힌 이 응답에만 담는다 — 방 조회·질문 응답에는 절대 담지 않는다
 */
data class AnswerResultResponse(
    val correct: Boolean,
    val attempts: AttemptStatusResponse?,
    val museSolved: String?,
    val nextStage: StageResponse?,
    val reward: InventoryItemResponse?,
    val truth: String?,
)

// ---------- 뮤즈와의 대화 (PLAN.md 5-7) ----------

/**
 * 대화 진행 상황. 지금까지 나온 뮤즈 대사와, 지금 고를 수 있는 문장만 준다 (뒷부분 대본은 내려주지 않는다).
 * 플레이어가 고른 문장은 저장하지 않으므로, 화면이 지난 선택을 기억해서 보여 준다.
 */
data class DialogueResponse(
    /** 대본이 몇 단계인지 (0 = 대화 없음) */
    val totalSteps: Int,
    /** 지금 단계 (0부터) */
    val step: Int,
    /** 0 ~ step 단계의 뮤즈 대사 (단계별 묶음). {nickname} 은 닉네임으로 바뀌어 있다 */
    val museLines: List<List<String>>,
    /** 지금 고를 수 있는 문장과 열쇠 낱말 (자동완성 후보). 끝났으면 빈 목록 */
    val replies: List<SuggestionResponse>,
    val finished: Boolean,
)

/**
 * 자동완성 후보 하나 (대화의 고를 문장 / 2단계의 물을 수 있는 질문).
 * 화면은 입력칸에 친 말에 keywords 중 하나가 들어 있을 때만 이 문장을 띄운다 (공백·대소문자 무시)
 */
data class SuggestionResponse(
    val text: String,
    val keywords: List<String>,
)

data class DialogueReplyRequest(
    /** replies 중 고른 문장의 번호 (0부터) */
    @field:NotNull(message = "고를 문장을 선택해주세요.")
    @field:Min(0)
    val replyIndex: Int?,
)

// ---------- 바다거북 스프 (PLAN.md 5-6) ----------

data class TurtleSoupAskRequest(
    @field:Schema(example = "등대에 다른 사람이 있었나요?")
    @field:NotBlank(message = "질문을 입력해주세요.")
    @field:Size(max = 300, message = "질문은 300자까지 쓸 수 있어요.")
    val question: String?,
)

/** 질문 하나와 판정. 자유 문장 없이 Verdict 하나만 */
data class TurtleSoupAnswerResponse(
    val question: String,
    val verdict: Verdict,
    /** 화면에 보이는 답 ("예" / "아니요" / "상관없습니다" / "답할 수 없습니다") */
    val verdictText: String,
    val askedAt: LocalDateTime,
)

/** 오늘 남은 질문 (PLAN.md 5-6: 단계마다 하루 30번, 자정에 초기화) */
data class QuestionLimitResponse(
    val max: Int,
    val remaining: Int,
)

/**
 * 이 방에서 한 질문 목록 + 오늘 남은 질문.
 * 질문 자동완성 방(2단계)이면 autocomplete = true, limit = null (하루 제한 없음), availableQuestions = 지금 물을 수 있는 질문 글.
 * judge = 답하는 이의 이름 (2단계 "뮤즈", 4·6단계 "판정관 ver.3").
 * 판정은 묻기 전에는 담지 않는다
 */
data class TurtleSoupHistoryResponse(
    val questions: List<TurtleSoupAnswerResponse>,
    val limit: QuestionLimitResponse?,
    val autocomplete: Boolean,
    val availableQuestions: List<SuggestionResponse>,
    val judge: String,
)

/** 질문 결과 + 오늘 남은 질문 (자동완성 방은 null) + 질문한 뒤 물을 수 있는 질문 (자동완성 방만, 새로 열린 질문 포함) */
data class TurtleSoupAskResponse(
    val answer: TurtleSoupAnswerResponse,
    val limit: QuestionLimitResponse?,
    val availableQuestions: List<SuggestionResponse>,
)
