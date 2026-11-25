package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.DialogueScriptRequest;
import com.single.snsanimal.admin.dto.StageAnswerRequest;
import com.single.snsanimal.admin.dto.StageAnswerResponse;
import com.single.snsanimal.admin.dto.StageContentRequest;
import com.single.snsanimal.admin.dto.StageContentResultResponse;
import com.single.snsanimal.admin.dto.TurtleSoupContentRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * /api/admin/** 는 ADMIN 만 (SecurityConfig).
 * 원고(story/)는 공개 저장소에 없으므로, 배포 서버에서 Swagger 로 방마다 아래 순서로 넣는다:
 * 내용(content) → 정답(answers) → 바다거북 스프면 진상·예상 질문표(turtle-soup) → 대화가 있으면 대본(dialogue)
 */
@Tag(name = "Admin - Stage", description = "관리자: 방 콘텐츠 등록")
@RestController
@RequestMapping("/api/admin/stages/{stageId}")
@RequiredArgsConstructor
public class AdminStageController {

    private final AdminStageService adminStageService;

    @Operation(summary = "방 내용", description = "문제 글, 맞혀야 할 것, 뮤즈의 말(시작·풀었을 때), 힌트(여는 순서). 보낸 값으로 통째로 바꾼다")
    @PutMapping("/content")
    public StageContentResultResponse updateContent(@PathVariable Long stageId,
                                                    @Valid @RequestBody StageContentRequest request) {
        return adminStageService.updateContent(stageId, request.getPuzzle(), request.getQuestion(),
                request.getMuseIntro(), request.getMuseSolved(), request.getHints());
    }

    @Operation(summary = "방 정답 등록", description = """
            공백 제거·소문자로 정규화해서 저장한다. 응답에는 정답 값 없이 그 방의 정답 개수만 담는다.
            한 방에 여러 표기를 등록할 수 있다. ADMIN_002 방 없음 · ADMIN_003 이미 등록됨""")
    @PostMapping("/answers")
    @ResponseStatus(HttpStatus.CREATED)
    public StageAnswerResponse addAnswer(@PathVariable Long stageId,
                                         @Valid @RequestBody StageAnswerRequest request) {
        return adminStageService.addAnswer(stageId, request.getAnswer());
    }

    @Operation(summary = "바다거북 스프: 진상·예상 질문표", description = """
            2·4·6단계만 (ROOM_004). 진상은 판정관에게만 쓰이고 응답에 담기지 않는다. 통째로 바꾼다.
            questionAutocomplete = true 면 질문 자동완성 방(2단계): 질문은 parentNo 질문을 물어야 열린다 (연쇄 해금).
            parentNo 는 앞 번호이고 답이 YES 인 질문이어야 한다 (ADMIN_005)""")
    @PutMapping("/turtle-soup")
    public StageContentResultResponse updateTurtleSoup(@PathVariable Long stageId,
                                                       @Valid @RequestBody TurtleSoupContentRequest request) {
        return adminStageService.updateTurtleSoup(stageId, request.getTruth(), request.getExpectedQuestions(),
                Boolean.TRUE.equals(request.getQuestionAutocomplete()));
    }

    @Operation(summary = "뮤즈와의 대화 대본", description = """
            단계 순서대로 { muse: [대사…], replies: [고를 문장…] }. 마지막 단계만 replies 가 비어 있어야 한다 (ADMIN_004).
            뮤즈 대사의 {nickname} 은 닉네임으로 바뀐다. 튜토리얼은 마지막 단계에서 정답을 알려 주고, 대화를 끝내야 정답을 낼 수 있다""")
    @PutMapping("/dialogue")
    public StageContentResultResponse updateDialogue(@PathVariable Long stageId,
                                                     @Valid @RequestBody DialogueScriptRequest request) {
        return adminStageService.updateDialogue(stageId, request.getSteps());
    }
}
