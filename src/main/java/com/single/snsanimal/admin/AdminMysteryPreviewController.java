package com.single.snsanimal.admin;

import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.mystery.MysteryService;
import com.single.snsanimal.mystery.dto.MysteryActionResponse;
import com.single.snsanimal.mystery.dto.MysteryDeductionRequest;
import com.single.snsanimal.mystery.dto.MysteryElapsedRequest;
import com.single.snsanimal.mystery.dto.MysteryEndingsResponse;
import com.single.snsanimal.mystery.dto.MysteryEvidenceRequest;
import com.single.snsanimal.mystery.dto.MysteryNoteRequest;
import com.single.snsanimal.mystery.dto.MysteryQuestionRequest;
import com.single.snsanimal.mystery.dto.MysteryReportRequest;
import com.single.snsanimal.mystery.dto.MysterySessionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 머더 미스터리 체험 (/admin/themes/mystery-preview/{caseId}): /api/mystery/** 와 같은 모양으로, 관리자 본인 대신
 * 그 관리자의 그림자 계정으로 부른다 → 관리자 본인의 판은 그대로, 공개 전 사건도 된다.
 * 비밀번호 재확인은 없다 (/api/admin/preview/** 는 AdminWebConfig 에서 뺀다). 관리자 권한은 SecurityConfig 가 검사한다.
 */
@Tag(name = "Admin - Preview", description = "관리자: 머더 미스터리 미리 체험 (내 판과 분리)")
@RestController
@RequestMapping("/api/admin/preview/mystery")
@RequiredArgsConstructor
public class AdminMysteryPreviewController {

    private final AdminPreviewService previewService;
    private final MysteryService mysteryService;

    private Long sandbox(AuthMember me) {
        return previewService.mysterySandbox(me.memberId());
    }

    @Operation(summary = "체험: 판 시작 · 이어 하기")
    @PostMapping("/cases/{caseId}/sessions")
    public MysterySessionResponse start(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId,
                                        @RequestParam(defaultValue = "false") boolean restart) {
        return mysteryService.start(sandbox(me), caseId, restart);
    }

    @Operation(summary = "체험: 판 다시 그리기")
    @GetMapping("/sessions/{sessionId}")
    public MysterySessionResponse session(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId) {
        return mysteryService.session(sandbox(me), sessionId);
    }

    @Operation(summary = "체험: 현장 보고")
    @PostMapping("/sessions/{sessionId}/reports")
    public MysteryActionResponse report(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @Valid @RequestBody MysteryReportRequest request) {
        return mysteryService.report(sandbox(me), sessionId, request.getLocation());
    }

    @Operation(summary = "체험: 질문")
    @PostMapping("/sessions/{sessionId}/questions")
    public MysteryActionResponse ask(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                     @Valid @RequestBody MysteryQuestionRequest request) {
        return mysteryService.ask(sandbox(me), sessionId, request.getNpcId(), request.getQuestionId());
    }

    @Operation(summary = "체험: 증거 보여 주기")
    @PostMapping("/sessions/{sessionId}/evidence")
    public MysteryActionResponse show(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                      @Valid @RequestBody MysteryEvidenceRequest request) {
        return mysteryService.show(sandbox(me), sessionId, request.getNpcId(), request.getClueId(), request.getNoteId());
    }

    @Operation(summary = "체험: 수첩에 적기")
    @PostMapping("/sessions/{sessionId}/notes")
    public MysteryActionResponse note(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                      @Valid @RequestBody MysteryNoteRequest request) {
        return mysteryService.note(sandbox(me), sessionId, request.getEventId());
    }

    @Operation(summary = "체험: 추리 제출")
    @PostMapping("/sessions/{sessionId}/deductions")
    public MysteryActionResponse deduce(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @Valid @RequestBody MysteryDeductionRequest request) {
        return mysteryService.deduce(sandbox(me), sessionId, request.getOptionIds(), request.getClueIds(),
                request.getNoteIds(), request.getNotePairs());
    }

    @Operation(summary = "체험: 마지막 단계부터 다시 (그림자 계정이 진실을 봤을 때)")
    @PostMapping("/cases/{caseId}/sessions/final")
    public MysterySessionResponse startAtFinal(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId) {
        return mysteryService.startAtFinal(sandbox(me), caseId);
    }

    @Operation(summary = "체험: 엔딩 모음 (그림자 계정 기준)")
    @GetMapping("/cases/{caseId}/endings")
    public MysteryEndingsResponse endings(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId) {
        return mysteryService.endings(sandbox(me), caseId);
    }

    @Operation(summary = "체험: 마지막 추리 재도전")
    @PostMapping("/sessions/{sessionId}/retry")
    public MysteryActionResponse retry(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId) {
        return mysteryService.retry(sandbox(me), sessionId);
    }

    @Operation(summary = "체험: 걸린 시간 저장")
    @PutMapping("/sessions/{sessionId}/elapsed")
    public ResponseEntity<Void> elapsed(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @Valid @RequestBody MysteryElapsedRequest request) {
        mysteryService.recordElapsed(sandbox(me), sessionId, request.getElapsedMs());
        return ResponseEntity.noContent().build();
    }

    // ---------------------------------------------------------------- 1대1 대화 방식 · 그림 (V28 · V30)

    @Operation(summary = "체험: 맞대 보기")
    @PostMapping("/sessions/{sessionId}/comparisons")
    public MysteryActionResponse compare(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                         @Valid @RequestBody com.single.snsanimal.mystery.dto.MysteryCompareRequest request) {
        return mysteryService.compare(sandbox(me), sessionId, request.getClueA(), request.getClueB());
    }

    @Operation(summary = "체험: 의심 메모")
    @PostMapping("/sessions/{sessionId}/memo")
    public MysteryActionResponse memo(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                      @RequestBody com.single.snsanimal.mystery.dto.MysteryMemoRequest request) {
        return mysteryService.memo(sandbox(me), sessionId, request.getNpcId());
    }

    @Operation(summary = "체험: 칸 나눈 최종 지목")
    @PostMapping("/sessions/{sessionId}/accusations")
    public MysteryActionResponse accuse(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @Valid @RequestBody com.single.snsanimal.mystery.dto.MysteryAccusationRequest request) {
        return mysteryService.accuse(sandbox(me), sessionId, request.getSlots().stream()
                .map(s -> new com.single.snsanimal.mystery.MysteryPlay.SlotAnswer(s.getOptionIds(), s.getClueIds())).toList());
    }

    @Operation(summary = "체험: 히든 문제 열기")
    @PostMapping("/sessions/{sessionId}/hidden")
    public MysteryActionResponse openHidden(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId) {
        return mysteryService.openHidden(sandbox(me), sessionId);
    }

    @Operation(summary = "체험: 히든 문제의 답")
    @PostMapping("/sessions/{sessionId}/hidden/answers")
    public MysteryActionResponse solveHidden(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                             @Valid @RequestBody com.single.snsanimal.mystery.dto.MysteryHiddenAnswerRequest request) {
        return mysteryService.solveHidden(sandbox(me), sessionId, request.getAnswer());
    }

    @Operation(summary = "체험: 사건 그림")
    @GetMapping("/sessions/{sessionId}/images/{imageId}")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @PathVariable Long imageId) {
        return com.single.snsanimal.mystery.MysteryController.imageResponse(mysteryService.image(sandbox(me), sessionId, imageId));
    }
}
