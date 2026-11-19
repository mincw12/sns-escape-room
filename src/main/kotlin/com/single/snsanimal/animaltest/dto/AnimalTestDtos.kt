package com.single.snsanimal.animaltest.dto

import com.single.snsanimal.animaltest.TestMode
import com.single.snsanimal.member.MemberStatus
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotNull

// 성향 테스트 요청·응답.
// 판단 기준(조건·방향·점수·모드 보너스)은 절대 응답에 넣지 않는다 (설계서 5.1).

/** 테스트 시작 */
data class StartTestRequest(
    @field:Schema(example = "NORMAL", description = "FAST(6문항) / NORMAL(18문항) / SLOW(54문항)")
    @field:NotNull(message = "테스트 모드를 선택해주세요.")
    val mode: TestMode?,
)

/** 출제된 문항 (문장만) */
data class QuestionResponse(
    val id: Long,
    val content: String,
)

data class StartTestResponse(
    val attemptId: Long,
    val mode: TestMode,
    val questions: List<QuestionResponse>,
)

/** 답 하나. 필드 누락은 서비스에서 ANIMAL_004 로 처리 */
data class AnswerItem(
    @field:Schema(example = "1")
    val questionId: Long?,
    @field:Schema(example = "true", description = "그렇다 true / 아니다 false")
    val agree: Boolean?,
)

data class SubmitAnswersRequest(
    @field:NotNull(message = "답변을 보내주세요.")
    val answers: List<AnswerItem>?,
)

/** 동물 정보 (화면 표시용). 이미지 경로는 에셋 교체 전까지 임시값 */
data class AnimalResponse(
    val id: Long,
    val code: String,
    val name: String,
    val description: String,
)

/** 답변 제출 결과: 점수 상위 2마리. 점수·순위 근거는 보여주지 않는다 */
data class CandidatesResponse(
    val candidates: List<AnimalResponse>,
)

data class ChooseAnimalRequest(
    @field:Schema(example = "6")
    @field:NotNull(message = "동물을 선택해주세요.")
    val animalId: Long?,
)

/**
 * 동물 선택 결과.
 * mainAnimalSet = true 면 가입 응시라서 메인 동물이 정해졌고 회원이 ACTIVE 가 됐다.
 * 이때 기존 Access 토큰에는 ONBOARDING 이 들어 있으므로 새 accessToken 으로 바꿔 써야 한다.
 * 재미로 다시 해본 응시(mainAnimalSet = false)면 기록만 남고 accessToken 은 null.
 */
data class ChoiceResponse(
    val animal: AnimalResponse,
    val mainAnimalSet: Boolean,
    val status: MemberStatus,
    val accessToken: String?,
    val expiresIn: Long?,
)
