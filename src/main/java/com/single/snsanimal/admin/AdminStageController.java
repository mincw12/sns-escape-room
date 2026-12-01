package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AnswerBlanksRequest;
import com.single.snsanimal.admin.dto.DialogueScriptRequest;
import com.single.snsanimal.admin.dto.StageAnswerRequest;
import com.single.snsanimal.admin.dto.StageAnswerResponse;
import com.single.snsanimal.admin.dto.StageContentRequest;
import com.single.snsanimal.admin.dto.StageContentResultResponse;
import com.single.snsanimal.admin.dto.StageRewardRequest;
import com.single.snsanimal.admin.dto.StageWordsRequest;
import com.single.snsanimal.admin.dto.TurtleSoupContentRequest;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.stage.StageImage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * /api/admin/** 는 ADMIN 만 (SecurityConfig). 바꾼 작업은 작업 기록에 남긴다 (정답·진상 값은 빼고).
 * 바꾸는 API 라서 먼저 POST /api/admin/reauth 로 관리자 비밀번호를 다시 확인해야 한다 (10분 유지, 아니면 ADMIN_014).
 * 원고(story/)는 공개 저장소에 없으므로, 배포 서버에서 Swagger 로 방마다 아래 순서로 넣는다:
 * 내용(content) → 정답(answers) → 이미지가 있으면 이미지(images) → 바다거북 스프면 진상·예상 질문표(turtle-soup) → 대화가 있으면 대본(dialogue)
 */
@Tag(name = "Admin - Stage", description = "관리자: 방 콘텐츠 등록")
@RestController
@RequestMapping("/api/admin/stages/{stageId}")
@RequiredArgsConstructor
public class AdminStageController {

    private final AdminStageService adminStageService;
    private final AdminAuditService audit;

    @Operation(summary = "방 내용", description = "문제 글, 맞혀야 할 것, 뮤즈의 말(시작·풀었을 때), 힌트(여는 순서). 보낸 값으로 통째로 바꾼다")
    @PutMapping("/content")
    public StageContentResultResponse updateContent(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                                                    @Valid @RequestBody StageContentRequest request) {
        StageContentResultResponse result = adminStageService.updateContent(stageId, request.getPuzzle(),
                request.getQuestion(), request.getMuseIntro(), request.getMuseSolved(), request.getHints());
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_STAGE_CONTENT, AdminActionLog.TargetType.STAGE, stageId,
                "문제·뮤즈의 말 교체, 힌트 " + result.getCount() + "개");
        return result;
    }

    @Operation(summary = "방 정답 · 스포 필터 단어 등록", description = """
            공백 제거·소문자·끝 문장부호 제거로 정규화해서 저장한다. 응답에는 값 없이 개수만 담는다.
            filterOnly = true 면 스포 필터 전용 단어 (정답 판정에 안 씀). 바다거북 스프는 정답 문장 하나 + 핵심 단어를 필터 전용으로.
            ADMIN_002 방 없음 · ADMIN_003 이미 등록됨""")
    @PostMapping("/answers")
    @ResponseStatus(HttpStatus.CREATED)
    public StageAnswerResponse addAnswer(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                                         @Valid @RequestBody StageAnswerRequest request) {
        boolean filterOnly = Boolean.TRUE.equals(request.getFilterOnly());
        StageAnswerResponse result = adminStageService.addAnswer(stageId, request.getAnswer(), filterOnly);
        // 정답·필터 단어 값은 기록에도 남기지 않는다 (기록을 보는 사람에게 정답이 드러나지 않게)
        audit.record(me.memberId(), AdminActionLog.Action.ADD_STAGE_ANSWER, AdminActionLog.TargetType.STAGE, stageId,
                (filterOnly ? "스포 필터 단어 추가" : "정답 표기 추가")
                        + " (이제 정답 " + result.getAnswerCount() + "개, 필터 단어 " + result.getFilterWordCount() + "개)");
        return result;
    }

    @Operation(summary = "빈칸 정답", description = """
            화면에 보일 문장(template, 빈칸 자리는 {1}, {2} …)과 빈칸마다의 허용 표현(blanks). 통째로 바꾼다.
            있으면 이 방은 빈칸마다 따로 내고 모든 빈칸이 맞아야 정답. template 을 비우면 지운다.
            빈칸 표현은 스포 필터에 쓰지 않는다 (흔한 말이 많아서) — 거를 표현은 정답 API 에 filterOnly 로 따로 넣는다.
            응답에는 빈칸 수만 담는다. ADMIN_011 형식 오류""")
    @PutMapping("/answer-blanks")
    public StageContentResultResponse updateAnswerBlanks(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                                                         @Valid @RequestBody AnswerBlanksRequest request) {
        StageContentResultResponse result = adminStageService.updateAnswerBlanks(stageId, request.getTemplate(),
                request.getBlanks());
        // 허용 표현은 정답이라 기록에 남기지 않는다
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_ANSWER_BLANKS, AdminActionLog.TargetType.STAGE, stageId,
                "빈칸 정답 " + result.getCount() + "칸");
        return result;
    }

    @Operation(summary = "바다거북 스프: 진상·예상 질문표", description = """
            2·4·6단계만 (ROOM_004). 진상은 판정관이 쓰고, 맞힌 사람의 정답 제출 응답에서만 공개된다. 통째로 바꾼다.
            questionAutocomplete = true 면 질문 자동완성 방(2단계): 질문은 parentNo 질문을 물어야 열린다 (연쇄 해금).
            parentNo 는 앞 번호이고 답이 YES 인 질문이어야 한다 (ADMIN_005).
            keywords = 열쇠 낱말. 자동완성 방에서는 질문마다 하나 이상 (그 낱말을 쳐야 질문이 뜬다, ADMIN_012)""")
    @PutMapping("/turtle-soup")
    public StageContentResultResponse updateTurtleSoup(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                                                       @Valid @RequestBody TurtleSoupContentRequest request) {
        boolean autocomplete = Boolean.TRUE.equals(request.getQuestionAutocomplete());
        StageContentResultResponse result = adminStageService.updateTurtleSoup(stageId, request.getTruth(),
                request.getExpectedQuestions(), autocomplete);
        // 진상은 기록에도 남기지 않는다
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_TURTLE_SOUP, AdminActionLog.TargetType.STAGE, stageId,
                "진상 교체, 예상 질문 " + result.getCount() + "개, 자동완성 " + (autocomplete ? "켬" : "끔"));
        return result;
    }

    @Operation(summary = "방 이미지", description = """
            문제 글 아래에 처음부터 보이는 이미지. 방마다 3장까지, 보낸 순서대로 통째로 바꾼다 (아무것도 안 보내면 모두 지움).
            files 와 alts(그림 설명, 200자 이하)는 같은 개수·같은 순서로 보낸다.
            PNG·JPEG·WebP 만 받고 형식은 파일 앞부분으로 판별한다. 한 장 2MB 이하. ADMIN_009 이미지 조건 어긋남""")
    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StageContentResultResponse replaceImages(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                                                    @RequestPart(value = "files", required = false) List<MultipartFile> files,
                                                    // Swagger 화면에 입력칸을 보여 주려고 남겨 둔다. 값은 아래 httpRequest 에서 읽는다
                                                    @RequestParam(value = "alts", required = false) List<String> alts,
                                                    HttpServletRequest httpRequest)
            throws IOException {
        List<MultipartFile> fileList = files == null ? List.of() : files;
        // @RequestParam List<String> 은 값 하나를 쉼표로 쪼갠다 ("길가, 지도 …" → 두 개) → 원래 값 그대로 읽는다
        String[] rawAlts = httpRequest.getParameterValues("alts");
        List<String> altList = rawAlts == null ? List.of() : List.of(rawAlts);
        if (fileList.size() != altList.size() || fileList.size() > StageImage.MAX_PER_STAGE) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE);
        }
        List<AdminStageService.ImageUpload> uploads = new ArrayList<>();
        for (int i = 0; i < fileList.size(); i++) {
            MultipartFile file = fileList.get(i);
            if (file.isEmpty() || file.getSize() > StageImage.MAX_BYTES) { // 크기부터 보고 나서 읽는다
                throw new BusinessException(ErrorCode.INVALID_IMAGE);
            }
            uploads.add(new AdminStageService.ImageUpload(file.getBytes(), altList.get(i)));
        }
        StageContentResultResponse result = adminStageService.replaceImages(stageId, uploads);
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_STAGE_IMAGES, AdminActionLog.TargetType.STAGE, stageId,
                "이미지 " + result.getCount() + "장");
        return result;
    }

    @Operation(summary = "방 보상", description = """
            방을 깨면 보관함에 들어가는 물품 (방마다 하나, 있으면 바꾼다).
            CARD 바늘 카드: hand(HOUR/MINUTE/SECOND) 필수. PICTURE 그 방의 1번 이미지: clockTime("12:10:30")은 그림 속 시각(참고용).
            PICTURE 는 clockX·clockY(시계 중심, 그림 너비·높이 대비 0~1)와 clockRadius(너비 대비)를 함께 넣으면
            7단계 확대 화면에서 시계를 화면 한가운데에 놓는다 (셋 다 넣거나 셋 다 비운다).
            ADMIN_010 형식 오류""")
    @PutMapping("/reward")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateReward(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                             @Valid @RequestBody StageRewardRequest request) {
        adminStageService.updateReward(stageId, request.getKind(), request.getName(), request.getHand(),
                request.getClockTime(),
                new AdminStageService.ClockPosition(request.getClockX(), request.getClockY(), request.getClockRadius()));
        // 어떤 바늘·시각인지는 7단계 풀이 재료라서 기록에 남기지 않는다
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_STAGE_REWARD, AdminActionLog.TargetType.STAGE, stageId,
                "보상 설정 (" + request.getKind() + ")");
    }

    @Operation(summary = "7단계 메타 퍼즐 단어", description = """
            확대한 그림 둘레에 놓는 단어. 통째로 바꾼다. angle = 12시 0°, 시계방향 (0 이상 360 미만),
            distance = 확대 원 반지름 대비 (1.05~3). 화면은 밝은 모드에서만 그린다. 응답에는 개수만. ADMIN_013 형식 오류""")
    @PutMapping("/words")
    public StageContentResultResponse updateWords(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                                                  @Valid @RequestBody StageWordsRequest request) {
        List<AdminStageService.WordInput> words = request.getWords().stream()
                .map(w -> new AdminStageService.WordInput(w.getWord(), w.getAngle(), w.getDistance()))
                .toList();
        StageContentResultResponse result = adminStageService.updateWords(stageId, words);
        // 단어와 위치는 풀이 재료라서 기록에 남기지 않는다
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_STAGE_WORDS, AdminActionLog.TargetType.STAGE, stageId,
                "단어 " + result.getCount() + "개");
        return result;
    }

    @Operation(summary = "뮤즈와의 대화 대본", description = """
            단계 순서대로 { muse: [대사…], replies: [{ text: 고를 문장, keywords: [열쇠 낱말…] }…] }. 마지막 단계만 replies 가 비어 있어야 한다 (ADMIN_004).
            고를 문장마다 열쇠 낱말이 하나 이상 있어야 한다 (플레이어가 그 낱말을 쳐야 문장이 뜬다, ADMIN_012).
            뮤즈 대사의 {nickname} 은 닉네임으로 바뀐다. 튜토리얼은 마지막 단계에서 정답을 알려 주고, 대화를 끝내야 정답을 낼 수 있다""")
    @PutMapping("/dialogue")
    public StageContentResultResponse updateDialogue(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                                                     @Valid @RequestBody DialogueScriptRequest request) {
        StageContentResultResponse result = adminStageService.updateDialogue(stageId, request.getSteps());
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_DIALOGUE, AdminActionLog.TargetType.STAGE, stageId,
                "대본 " + result.getCount() + "단계");
        return result;
    }
}
