package com.single.snsanimal.stage;

import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.stage.dto.AnswerResultResponse;
import com.single.snsanimal.stage.dto.AnswerSubmitRequest;
import com.single.snsanimal.stage.dto.DialogueReplyRequest;
import com.single.snsanimal.stage.dto.DialogueResponse;
import com.single.snsanimal.stage.dto.HintsResponse;
import com.single.snsanimal.stage.dto.RoomResponse;
import com.single.snsanimal.stage.dto.TurtleSoupAskRequest;
import com.single.snsanimal.stage.dto.TurtleSoupAskResponse;
import com.single.snsanimal.stage.dto.TurtleSoupHistoryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** 방탈출. 모든 API 는 "지금 진행 중인 방"에만 쓴다 — 다른 방은 열 수 없다 (PLAN.md 5-4) */
@Tag(name = "Room", description = "방탈출")
@RestController
@RequestMapping("/api/rooms/current")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;
    private final DialogueService dialogueService;
    private final TurtleSoupService turtleSoupService;

    @Operation(summary = "지금 있는 방", description = "문제, 맞혀야 할 것, 뮤즈의 말(시작), 남은 시도, 연 힌트, 이미지 목록(파일은 images[].url). 정답·진상은 내려주지 않는다. 모든 방을 탈출했으면 stage = null")
    @GetMapping
    public RoomResponse currentRoom(@AuthenticationPrincipal AuthMember me) {
        return roomService.currentRoom(me.memberId());
    }

    @Operation(summary = "정답 제출", description = """
            공백 제거·소문자로 맞춰 비교한다. 첫 시도부터 1시간 동안 10번까지.
            빈칸 정답 방(answerTemplate 있음)은 blanks 에 빈칸 순서대로 내고, 모든 빈칸이 맞아야 정답. 아니면 answer 한 줄.
            맞히면 뮤즈의 말(풀었을 때)과 함께 지금 방을 탈출하고 다음 방에 들어간다 (nextStage, 부의 마지막 방이면 null).
            ROOM_001 진행 중인 방 없음 · ROOM_002 정답 미등록 · ROOM_003 횟수 초과 · ROOM_009 튜토리얼 대화 미완료 (모두 기록되지 않음)""")
    @PostMapping("/answers")
    public AnswerResultResponse submit(@AuthenticationPrincipal AuthMember me,
                                       @Valid @RequestBody AnswerSubmitRequest request) {
        return roomService.submit(me.memberId(), request.getAnswer(), request.getBlanks());
    }

    @Operation(summary = "힌트 하나 더 열기", description = "앞에서부터 하나씩. 연 힌트 전부를 돌려준다. ROOM_006 더 없음")
    @PostMapping("/hints")
    public HintsResponse openHint(@AuthenticationPrincipal AuthMember me) {
        return roomService.openHint(me.memberId());
    }

    @Operation(summary = "방 이미지 한 장", description = """
            지금 있는 방의 seq 번째 이미지 (방 응답의 images[].url). 다른 방의 이미지는 받을 수 없다.
            ROOM_001 진행 중인 방 없음 · ROOM_012 이미지 없음""")
    @GetMapping("/images/{seq}")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal AuthMember me, @PathVariable int seq) {
        StageImageStorage.Content image = roomService.image(me.memberId(), seq);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                // 로그인한 사람만 받는 이미지 → 공유 캐시(프록시)에는 남기지 않고 이 브라우저에만 1시간.
                // 주소에 이미지 버전(v = 행 id)이 붙어서, 관리자가 그림을 바꾸면 주소가 바뀌어 새로 받는다
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(image.getData());
    }

    @Operation(summary = "뮤즈와의 대화", description = "지금 단계까지의 뮤즈 대사와 지금 고를 수 있는 문장(자동완성 후보). 대본 뒷부분은 내려주지 않는다")
    @GetMapping("/dialogue")
    public DialogueResponse dialogue(@AuthenticationPrincipal AuthMember me) {
        return dialogueService.current(me.memberId());
    }

    @Operation(summary = "대화에서 문장 고르기", description = "replies 중 replyIndex 번째를 골라 다음 단계로. ROOM_007 대화 없음 · ROOM_008 이미 끝남")
    @PostMapping("/dialogue")
    public DialogueResponse reply(@AuthenticationPrincipal AuthMember me,
                                  @Valid @RequestBody DialogueReplyRequest request) {
        return dialogueService.reply(me.memberId(), request.getReplyIndex());
    }

    @Operation(summary = "바다거북 스프: 내 질문 목록", description = """
            2·4·6단계에서만. 오늘 남은 질문(하루 30번)도 함께. ROOM_004 바다거북 스프 방이 아님.
            질문 자동완성 방(2단계)이면 autocomplete = true, limit = null(제한 없음), availableQuestions = 지금 물을 수 있는 질문 글""")
    @GetMapping("/questions")
    public TurtleSoupHistoryResponse questions(@AuthenticationPrincipal AuthMember me) {
        return turtleSoupService.history(me.memberId());
    }

    @Operation(summary = "바다거북 스프: 질문하기", description = """
            판정관(2단계 뮤즈, 4·6단계 판정관 ver.3)이 예 / 아니요 / 상관없습니다 / 답할 수 없습니다 중 하나로만 답한다.
            지금은 예상 질문표에 있는 질문만 판정한다 (AI 판정관은 MVP 5-1).
            단계마다 하루 30번 (ROOM_010). ROOM_005 판정하지 못함 (기록되지 않고 횟수에도 안 셈).
            질문 자동완성 방(2단계): 열린 질문만 받고(ROOM_011, 기록 안 됨) 하루 제한 없음. 응답의 availableQuestions 에 새로 열린 질문이 들어 있다""")
    @PostMapping("/questions")
    public TurtleSoupAskResponse ask(@AuthenticationPrincipal AuthMember me,
                                     @Valid @RequestBody TurtleSoupAskRequest request) {
        return turtleSoupService.ask(me.memberId(), request.getQuestion());
    }
}
