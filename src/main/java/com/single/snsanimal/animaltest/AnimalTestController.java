package com.single.snsanimal.animaltest;

import com.single.snsanimal.animaltest.dto.CandidatesResponse;
import com.single.snsanimal.animaltest.dto.ChoiceResponse;
import com.single.snsanimal.animaltest.dto.ChooseAnimalRequest;
import com.single.snsanimal.animaltest.dto.StartTestRequest;
import com.single.snsanimal.animaltest.dto.StartTestResponse;
import com.single.snsanimal.animaltest.dto.SubmitAnswersRequest;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 성향 테스트. 로그인 필요 (ONBOARDING 도 호출 가능 — SecurityConfig 의 ONBOARDING_ALLOWED_API) */
@Tag(name = "Animal Test", description = "성향 테스트: 출제 → 답변 → 동물 선택")
@RestController
@RequestMapping("/api/onboarding/tests")
@RequiredArgsConstructor
public class AnimalTestController {

    private final AnimalTestService animalTestService;

    @Operation(summary = "테스트 시작 (출제)", description = "문항은 문장만 내려준다. 판단 기준(조건·점수)은 비공개")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StartTestResponse start(@AuthenticationPrincipal AuthMember authMember,
                                   @Valid @RequestBody StartTestRequest request) {
        return animalTestService.start(authMember.memberId(), request.getMode());
    }

    @Operation(summary = "답변 제출", description = "출제된 모든 문항에 한 번씩. 결과로 점수 상위 2마리(이름·설명만)")
    @PostMapping("/{attemptId}/answers")
    public CandidatesResponse submitAnswers(@AuthenticationPrincipal AuthMember authMember,
                                            @PathVariable Long attemptId,
                                            @Valid @RequestBody SubmitAnswersRequest request) {
        return animalTestService.submitAnswers(authMember.memberId(), attemptId, request.getAnswers());
    }

    @Operation(summary = "동물 선택",
            description = "가입 응시면 메인 동물 확정 + ACTIVE + 새 accessToken. 재미로 다시 해본 응시면 기록만")
    @PostMapping("/{attemptId}/choice")
    public ChoiceResponse choose(@AuthenticationPrincipal AuthMember authMember,
                                 @PathVariable Long attemptId,
                                 @Valid @RequestBody ChooseAnimalRequest request) {
        return animalTestService.choose(authMember.memberId(), attemptId, request.getAnimalId());
    }
}
