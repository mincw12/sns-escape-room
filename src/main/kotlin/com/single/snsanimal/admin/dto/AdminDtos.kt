package com.single.snsanimal.admin.dto

import com.single.snsanimal.stage.ClockHand
import com.single.snsanimal.stage.StageReward
import com.single.snsanimal.stage.Verdict
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/**
 * 탈퇴 보관 항목. 삭제 판단에 필요한 값만 내려준다 (원래 이메일은 넣지 않음 — 필요 이상의 개인정보 노출 방지)
 */
data class WithdrawnMemberResponse(
    val id: Long,
    val memberId: Long,
    val loginId: String,
    val nickname: String,
    val withdrawnAt: LocalDateTime,
    /** 30일이 지나 삭제 가능한지 */
    val deletable: Boolean,
)

/** 페이지 응답 (Spring 의 Page 를 그대로 내보내면 내부 구조가 노출되고 형식이 버전마다 바뀌어서 직접 정의) */
data class PageResponse<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

data class DeleteWithdrawnMembersRequest(
    @field:Schema(example = "[1, 2, 3]")
    @field:NotEmpty(message = "삭제할 항목을 선택해주세요.")
    @field:Size(max = 100, message = "한 번에 100개까지 삭제할 수 있습니다.")
    val ids: List<Long>?,
)

data class DeleteResultResponse(
    val deletedCount: Int,
)

data class StageAnswerRequest(
    @field:Schema(example = "달빛")
    @field:NotBlank(message = "정답을 입력해주세요.")
    @field:Size(max = 100, message = "정답은 100자까지 등록할 수 있습니다.")
    val answer: String?,
    /**
     * true 면 스포 규칙 필터 전용 단어 (정답 판정에 쓰지 않음, PLAN.md 7-1). 기본 false.
     * 바다거북 스프는 정답 문장을 그대로 하나 넣고, 핵심 단어를 필터 전용으로 따로 넣는다
     */
    @field:Schema(example = "false")
    val filterOnly: Boolean? = false,
)

/** 정답 등록 결과. 관리자 응답에도 정답 값은 담지 않는다 (docs/SCHEMA.md) — 개수만 */
data class StageAnswerResponse(
    val stageId: Long,
    /** 이 방에서 정답으로 인정하는 표기 개수 */
    val answerCount: Long,
    /** 이 방의 스포 필터 전용 단어 개수 */
    val filterWordCount: Long,
)

// ---------- 방 콘텐츠 (원고는 공개 저장소에 두지 않고 이 API 로 넣는다) ----------

/** 모든 방 공통: 문제 글, 맞혀야 할 것, 뮤즈의 말, 힌트. 보낸 값으로 통째로 바꾼다 */
data class StageContentRequest(
    @field:Schema(example = "자정, 섬의 등대 불이 처음으로 꺼졌다. …")
    @field:NotBlank(message = "문제 글을 입력해주세요.")
    @field:Size(max = 5000)
    val puzzle: String?,
    @field:Schema(example = "등대지기는 어디로 갔을까?")
    @field:Size(max = 200)
    val question: String?,
    @field:Schema(example = "예나 아니오로 답할 수 있게 물어봐 주세요.")
    @field:Size(max = 1000)
    val museIntro: String?,
    @field:Schema(example = "정답이에요!")
    @field:Size(max = 1000)
    val museSolved: String?,
    @field:Schema(example = "[\"불이 꺼진 시각부터 생각해 보세요.\", \"등대지기는 혼자였을까요?\"]")
    @field:Size(max = 10)
    val hints: List<String>?,
)

/** 바다거북 스프(2·4·6단계) 전용: 진상과 예상 질문표. 보낸 값으로 통째로 바꾼다 */
data class TurtleSoupContentRequest(
    @field:Schema(example = "등대지기는 매일 밤 같은 시각에 불을 켰다. …")
    @field:NotBlank(message = "진상을 입력해주세요.")
    @field:Size(max = 10000)
    val truth: String?,
    @field:Valid
    @field:NotNull
    @field:Size(max = 200)
    val expectedQuestions: List<ExpectedQuestionRequest>?,
    /**
     * 질문 자동완성 방인지 (PLAN.md 5-6, 1부 2단계). true 면 열린 질문만 자동완성으로 보여 주고 그 질문만 받는다.
     * 보내지 않으면 false
     */
    @field:Schema(example = "true")
    val questionAutocomplete: Boolean?,
)

data class ExpectedQuestionRequest(
    @field:Schema(example = "등대에 다른 사람이 있었나요?")
    @field:NotBlank
    @field:Size(max = 300)
    val question: String?,
    @field:Schema(example = "NO")
    @field:NotNull
    val verdict: Verdict?,
    /**
     * 먼저 물어야 열리는 질문의 번호 (이 목록의 1부터 센 순서). 비우면 처음부터 열린다.
     * 부모는 앞 번호이고 답이 YES 인 질문이어야 한다 (ADMIN_005). 자동완성 방에서만 쓰인다
     */
    @field:Schema(example = "1")
    val parentNo: Int?,
    /**
     * 열쇠 낱말 (다섯 개까지, 하나에 20자, 쉼표 없이). 질문 자동완성 방에서는 하나 이상 꼭 있어야 한다 —
     * 플레이어가 이 낱말을 쳐야 그 질문이 뜬다 (ADMIN_012)
     */
    @field:Schema(example = "[\"숫자\", \"주소\"]")
    val keywords: List<String>?,
)

/**
 * 뮤즈와의 대화 대본 (1·3·5단계). 단계 순서대로. 마지막 단계만 replies 가 비어 있어야 한다 (대화의 끝).
 * 뮤즈 대사의 {nickname} 은 플레이어 닉네임으로 바뀐다. 보낸 값으로 통째로 바꾼다.
 */
data class DialogueScriptRequest(
    @field:Valid
    @field:NotEmpty
    @field:Size(max = 100)
    val steps: List<DialogueStepRequest>?,
)

data class DialogueStepRequest(
    @field:Schema(example = "[\"반가워요, {nickname}님. 저는 이 도시의 안내자 뮤즈예요.\"]")
    @field:NotEmpty
    @field:Size(max = 20)
    val muse: List<String>?,
    @field:Valid
    @field:Size(max = 20)
    val replies: List<DialogueReplyRequest>?,
)

/** 플레이어가 고를 수 있는 문장 + 열쇠 낱말 (하나 이상, 이 낱말을 쳐야 자동완성에 뜬다. ADMIN_012) */
data class DialogueReplyRequest(
    @field:Schema(example = "여기는 어디죠?")
    val text: String?,
    @field:Schema(example = "[\"어디\", \"여기\"]")
    val keywords: List<String>?,
)

/**
 * 방을 깨면 보관함에 들어가는 보상 (1부 작업 명세 1-1). 방마다 하나, 보낸 값으로 바꾼다.
 * - CARD: hand 필수 (HOUR / MINUTE / SECOND)
 * - PICTURE: 별도로 등록한 보상 그림 (바늘은 그림에 그려 둔다). hand 는 보내지 않는다
 */
data class StageRewardRequest(
    @field:Schema(example = "CARD")
    @field:NotNull
    val kind: StageReward.Kind?,
    @field:Schema(example = "1단계 힌트")
    @field:NotBlank
    @field:Size(max = StageReward.MAX_NAME_LENGTH)
    val name: String?,
    /** CARD 만 (필수). PICTURE 는 비운다 */
    @field:Schema(example = "HOUR")
    val hand: ClockHand?,
)

/**
 * 7단계 메타 퍼즐 단어 (명세 8-3). 보낸 값으로 통째로 바꾼다. 정답·오답·가짜 구분은 보내지 않는다
 * (화면에서 겉모습으로 구분되면 안 된다)
 */
data class StageWordsRequest(
    @field:Valid
    @field:NotNull
    @field:Size(max = 40)
    val words: List<StageWordRequest>?,
)

data class StageWordRequest(
    @field:Schema(example = "ALPHA")
    val word: String?,
    /** 12시 = 0°, 시계방향. 0 이상 360 미만 */
    @field:Schema(example = "4")
    val angle: Double?,
)

/**
 * 빈칸 정답 (1부 작업 명세 1-4). 보낸 값으로 통째로 바꾼다. template 을 비우면 빈칸 정답을 지운다.
 * template: 화면에 보일 문장, 빈칸 자리는 {1}, {2} … / blanks: 빈칸 순서대로 허용 표현 목록
 */
data class AnswerBlanksRequest(
    @field:Schema(example = "{1}은 {2} 중이었고, {3}는 {4}를 챙겼다")
    @field:Size(max = 300)
    val template: String?,
    @field:Schema(example = "[[\"여행객\", \"관광객\"], [\"캠핑\", \"야영\"], [\"안내자\", \"길잡이\"], [\"지도\", \"물\"]]")
    @field:Size(max = 10)
    val blanks: List<List<String>>?,
)

/** 관리자 비밀번호 다시 확인 (바꾸는 관리자 작업 전, 10분 유지) */
data class AdminReauthRequest(
    @field:NotBlank(message = "비밀번호를 입력해주세요.")
    @field:Size(max = 100)
    val password: String?,
)

data class AdminReauthResponse(
    /** 확인이 유지되는 시각 (서울 기준) */
    val validUntil: LocalDateTime,
)

/** 콘텐츠 등록 결과 (원고 내용은 다시 돌려주지 않는다) */
data class StageContentResultResponse(
    val stageId: Long,
    /** 등록된 항목 개수 (힌트 수 / 예상 질문 수 / 대본 단계 수) */
    val count: Int,
)

/**
 * 퍼즐 방(3·5단계)의 해독할 글 + 해독문. 보낸 값으로 통째로 바꾼다.
 * inscription: 한 줄 = 한 문장, 빈 줄 = 묶음 구분, 토큰 = 그림 id 또는 id:past · id:future · id:ban (문장 끝 그림에만)
 * reading: 맞혔을 때 '해독문 보기'로 보여 줄 해독문 (맞힌 응답에만 담긴다)
 */
data class InscriptionRequest(
    @field:Schema(example = "me water eye\nperson fire light:past\n\nday sleep:ban")
    @field:NotBlank(message = "해독할 글을 입력해주세요.")
    @field:Size(max = 2000)
    val inscription: String?,
    @field:Schema(example = "나는 물을 보았다 / …")
    @field:Size(max = 2000)
    val reading: String?,
)

/** 방탈출 관리 화면: 단계 하나의 공개 상태 (V16). preparingSince = 준비 중이 된 시각 (공개면 null) */
data class StageStatusResponse(
    val stageId: Long,
    val partNo: Int,
    val stageNo: Int,
    val stageType: com.single.snsanimal.stage.StageType,
    val preparing: Boolean,
    val preparingSince: LocalDateTime?,
)
