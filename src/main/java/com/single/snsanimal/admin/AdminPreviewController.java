package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminPreviewStartRequest;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.stage.DialogueService;
import com.single.snsanimal.stage.InventoryService;
import com.single.snsanimal.stage.RoomService;
import com.single.snsanimal.stage.StageImageStorage;
import com.single.snsanimal.stage.TurtleSoupService;
import com.single.snsanimal.stage.dto.AnswerResultResponse;
import com.single.snsanimal.stage.dto.AnswerSubmitRequest;
import com.single.snsanimal.stage.dto.DialogueReplyRequest;
import com.single.snsanimal.stage.dto.DialogueResponse;
import com.single.snsanimal.stage.dto.HintsResponse;
import com.single.snsanimal.stage.dto.InventoryResponse;
import com.single.snsanimal.stage.dto.RoomResponse;
import com.single.snsanimal.stage.dto.TurtleSoupAskRequest;
import com.single.snsanimal.stage.dto.TurtleSoupAskResponse;
import com.single.snsanimal.stage.dto.TurtleSoupHistoryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * 관리자 체험: 방 API(/api/rooms/current/**) · 보관함 API(/api/inventory/**)와 같은 모양으로, 관리자 본인 대신
 * 그 관리자의 그림자 계정({@link AdminPreviewService})으로 부른다. 관리자 본인의 진행 · 기록은 바뀌지 않는다.
 * 그림자 계정만 바꾸므로 비밀번호 재확인은 걸지 않는다 (AdminWebConfig 에서 경로를 뺀다). 관리자 권한은 SecurityConfig 가 검사한다.
 * ADMIN_018 체험을 시작하지 않음 (먼저 POST /start)
 */
@Tag(name = "Admin - Preview", description = "관리자: 방탈출 미리 체험 (내 진행과 분리)")
@RestController
@RequestMapping("/api/admin/preview")
@RequiredArgsConstructor
public class AdminPreviewController {

    private final AdminPreviewService previewService;
    private final RoomService roomService;
    private final DialogueService dialogueService;
    private final TurtleSoupService turtleSoupService;
    private final InventoryService inventoryService;

    private Long sandbox(AuthMember me) {
        return previewService.sandbox(me.memberId());
    }

    @Operation(summary = "체험 시작", description = "고른 방부터 처음 상태로 (앞 방은 탈출, 뒤 방 기록은 지움). 준비 중인 방도 된다. ADMIN_002 방 없음")
    @PostMapping("/start")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void start(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody AdminPreviewStartRequest request) {
        previewService.start(me.memberId(), request.getStageId());
    }

    @Operation(summary = "지금 방 처음부터", description = "시도 · 힌트 · 대화 · 질문 기록을 지운다")
    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@AuthenticationPrincipal AuthMember me) {
        previewService.reset(me.memberId());
    }

    // ---------- 방 (/api/rooms/current/** 와 같다) ----------

    @Operation(summary = "체험 중인 방")
    @GetMapping("/room")
    public RoomResponse room(@AuthenticationPrincipal AuthMember me) {
        return roomService.currentRoom(sandbox(me));
    }

    @Operation(summary = "체험: 정답 제출")
    @PostMapping("/room/answers")
    public AnswerResultResponse submit(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody AnswerSubmitRequest request) {
        return roomService.submit(sandbox(me), request.getAnswer(), request.getBlanks());
    }

    @Operation(summary = "체험: 힌트 하나 더")
    @PostMapping("/room/hints")
    public HintsResponse openHint(@AuthenticationPrincipal AuthMember me) {
        return roomService.openHint(sandbox(me));
    }

    @Operation(summary = "체험: 방 이미지 한 장")
    @GetMapping("/room/images/{seq}")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal AuthMember me, @PathVariable int seq) {
        return imageResponse(roomService.image(sandbox(me), seq));
    }

    @Operation(summary = "체험: 뮤즈와의 대화")
    @GetMapping("/room/dialogue")
    public DialogueResponse dialogue(@AuthenticationPrincipal AuthMember me) {
        return dialogueService.current(sandbox(me));
    }

    @Operation(summary = "체험: 대화에서 문장 고르기")
    @PostMapping("/room/dialogue")
    public DialogueResponse reply(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody DialogueReplyRequest request) {
        return dialogueService.reply(sandbox(me), request.getReplyIndex());
    }

    @Operation(summary = "체험: 바다거북 스프 질문 목록")
    @GetMapping("/room/questions")
    public TurtleSoupHistoryResponse questions(@AuthenticationPrincipal AuthMember me) {
        return turtleSoupService.history(sandbox(me));
    }

    @Operation(summary = "체험: 바다거북 스프 질문하기")
    @PostMapping("/room/questions")
    public TurtleSoupAskResponse ask(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody TurtleSoupAskRequest request) {
        return turtleSoupService.ask(sandbox(me), request.getQuestion());
    }

    // ---------- 보관함 (/api/inventory/** 와 같다) ----------

    @Operation(summary = "체험: 보관함")
    @GetMapping("/inventory")
    public InventoryResponse inventory(@AuthenticationPrincipal AuthMember me) {
        return inventoryService.inventory(sandbox(me));
    }

    @Operation(summary = "체험: 보관함 그림 한 장")
    @GetMapping("/inventory/{stageId}/image")
    public ResponseEntity<byte[]> inventoryImage(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                                                 @RequestParam(defaultValue = "false") boolean thumbnail) {
        return imageResponse(inventoryService.image(sandbox(me), stageId, thumbnail));
    }

    /** 방 · 보관함 이미지와 같은 캐시 규칙 (주소의 ?v= 가 그림이 바뀔 때마다 달라진다) */
    private static ResponseEntity<byte[]> imageResponse(StageImageStorage.Content image) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(image.getData());
    }
}
