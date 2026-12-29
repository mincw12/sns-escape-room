package com.single.snsanimal.mystery;

import com.single.snsanimal.global.security.AuthMember;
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
 * 머더 미스터리 (PLAN.md 6-5). 행동마다 서버가 그 결과 하나만 더해 돌려준다 — 정답 · 안 들은 대사는 내려보내지 않는다.
 * 모든 행동 응답 = 이번 행동의 기록 한 줄(entry) + 바뀐 판 전체(session)
 */
@Tag(name = "Mystery", description = "머더 미스터리: 현장 보고 · 심문 · 수첩 · 추리")
@RestController
@RequestMapping("/api/mystery")
@RequiredArgsConstructor
public class MysteryController {

    private final MysteryService mysteryService;

    @Operation(summary = "판 시작 · 이어 하기", description = """
            진행 중인 판이 있으면 그 판을 돌려준다. restart = true 면 그 판을 버리고 처음부터.
            MYSTERY_001 사건 없음(공개 전 사건은 관리자 · 테스트 계정만) · MYSTERY_002 사건 내용 준비 안 됨""")
    @PostMapping("/cases/{caseId}/sessions")
    public MysterySessionResponse start(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId,
                                        @RequestParam(defaultValue = "false") boolean restart) {
        return mysteryService.start(me.memberId(), caseId, restart);
    }

    @Operation(summary = "판 다시 그리기", description = "새로고침했을 때. 행동 기록으로 수첩 · 교신 기록을 되살린다. MYSTERY_003 내 판이 아님")
    @GetMapping("/sessions/{sessionId}")
    public MysterySessionResponse session(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId) {
        return mysteryService.session(me.memberId(), sessionId);
    }

    @Operation(summary = "현장 보고", description = """
            location(session.locations 중 하나)을 살펴 달라고 한다. 아직 못 찾은 단서 하나를 찾으면 수첩에 들어간다.
            MYSTERY_004 끝난 판 · MYSTERY_005 지금 살펴볼 수 없는 곳""")
    @PostMapping("/sessions/{sessionId}/reports")
    public MysteryActionResponse report(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @Valid @RequestBody MysteryReportRequest request) {
        return mysteryService.report(me.memberId(), sessionId, request.getLocation());
    }

    @Operation(summary = "질문", description = """
            인물에게 준비된 질문을 한다 (직접 묻기는 화면이 열쇠 낱말로 질문을 고른다). 준비된 대답이 없으면 인물의 기본 말.
            MYSTERY_005 없는 인물 · 아직 열리지 않은 질문""")
    @PostMapping("/sessions/{sessionId}/questions")
    public MysteryActionResponse ask(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                     @Valid @RequestBody MysteryQuestionRequest request) {
        return mysteryService.ask(me.memberId(), sessionId, request.getNpcId(), request.getQuestionId());
    }

    @Operation(summary = "증거 보여 주기", description = """
            수첩의 단서(clueId) 또는 수첩에 적은 말(noteId) 하나를 보여 준다. 모르는 증거면 인물의 기본 말.
            MYSTERY_005 갖지 않은 단서 · 둘 다 / 둘 다 없음""")
    @PostMapping("/sessions/{sessionId}/evidence")
    public MysteryActionResponse show(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                      @Valid @RequestBody MysteryEvidenceRequest request) {
        return mysteryService.show(me.memberId(), sessionId, request.getNpcId(), request.getClueId(), request.getNoteId());
    }

    @Operation(summary = "수첩에 적기", description = """
            교신 기록의 대화 한 줄(QUESTION · EVIDENCE)을 수첩에 적는다. 적은 말은 증거로 보여 주거나 추리에 낼 수 있다.
            entry 는 null (교신 기록에는 안 보이고 session.notes 에 생긴다). MYSTERY_005 대화가 아님 · MYSTERY_007 이미 적음""")
    @PostMapping("/sessions/{sessionId}/notes")
    public MysteryActionResponse note(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                      @Valid @RequestBody MysteryNoteRequest request) {
        return mysteryService.note(me.memberId(), sessionId, request.getEventId());
    }

    @Operation(summary = "추리 제출", description = """
            지금 단계에 고른 것(optionIds)과 증거(clueIds + noteIds, 단계의 evidenceCount 개)를 낸다. 서버가 채점한다.
            틀려도 벌점 없이 다시 낼 수 있다. 맞히면 다음 단계가 열린다 (entry.correct).
            마지막 단계(범인 지목)는 한 번 내면 판이 끝나고 session.ending 이 생긴다 (TRUE 진실 · INSUFFICIENT 증거 부족 · WRONGFUL 누명).
            증거 부족이면 같은 판에서 한 번 재도전할 수 있다 (POST .../retry).
            notePairs: 같은 인물의 적은 말 두 개를 '모순' 으로 묶어 증거 한 칸으로 낸다 (둘 중 하나가 인정되는 말이면 인정).
            MYSTERY_006 형식이 틀림 (이 단계에 없는 것 · 하나만 고르는 단계에 여럿 · 증거 수가 다름 · 갖지 않은 단서)""")
    @PostMapping("/sessions/{sessionId}/deductions")
    public MysteryActionResponse deduce(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @Valid @RequestBody MysteryDeductionRequest request) {
        return mysteryService.deduce(me.memberId(), sessionId, request.getOptionIds(), request.getClueIds(),
                request.getNoteIds(), request.getNotePairs());
    }

    @Operation(summary = "마지막 단계부터 다시", description = """
            진실 엔딩을 본 회원만 (아니면 MYSTERY_009). 진실을 본 마지막 판의 수사 기록(보고 · 질문 · 증거 · 수첩 · 앞 단계 추리)을
            새 판으로 옮기고 마지막 지목만 빼서 마지막 단계에서 시작한다. 진행 중인 판은 버린다. startStage = 마지막 단계""")
    @PostMapping("/cases/{caseId}/sessions/final")
    public MysterySessionResponse startAtFinal(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId) {
        return mysteryService.startAtFinal(me.memberId(), caseId);
    }

    @Operation(summary = "엔딩 모음", description = """
            이 사건에서 본 엔딩 (collected / total). 끝낸 판의 엔딩 + 재도전한 판의 첫 결과.
            못 본 엔딩은 종류만 (title = null). 재도전으로만 얻은 엔딩은 retryOnly. MYSTERY_001 없는 사건 · 공개 전""")
    @GetMapping("/cases/{caseId}/endings")
    public MysteryEndingsResponse endings(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId) {
        return mysteryService.endings(me.memberId(), caseId);
    }

    @Operation(summary = "마지막 추리 재도전", description = """
            증거 부족 엔딩으로 끝난 판을 다시 진행 중으로 돌린다 (한 판에 한 번). 단서 · 수첩 · 기록은 그대로, 첫 결과는 판에 남는다.
            entry 는 없다 (null). MYSTERY_008 증거 부족이 아니거나 이미 재도전함""")
    @PostMapping("/sessions/{sessionId}/retry")
    public MysteryActionResponse retry(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId) {
        return mysteryService.retry(me.memberId(), sessionId);
    }

    @Operation(summary = "맞대 보기 (V28)", description = """
            수첩의 단서 두 개를 맞대 본다. 정해 둔 짝이면 entry.correct = true · line · gained(새로 생긴 단서 이름, 처음일 때만),
            아니면 correct = false · plain. 벌점 없음. MYSTERY_005 같은 단서 · 갖지 않은 단서""")
    @PostMapping("/sessions/{sessionId}/comparisons")
    public MysteryActionResponse compare(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                         @Valid @RequestBody com.single.snsanimal.mystery.dto.MysteryCompareRequest request) {
        return mysteryService.compare(me.memberId(), sessionId, request.getClueA(), request.getClueB());
    }

    @Operation(summary = "의심 메모 (V28)", description = "session.memo.open 일 때 한 번. npcId 가 없으면 건너뜀. 결과에 영향 없음. MYSTERY_005 지금은 못 적음")
    @PostMapping("/sessions/{sessionId}/memo")
    public MysteryActionResponse memo(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                      @RequestBody com.single.snsanimal.mystery.dto.MysteryMemoRequest request) {
        return mysteryService.memo(me.memberId(), sessionId, request.getNpcId());
    }

    @Operation(summary = "칸 나눈 최종 지목 (V28)", description = """
            session.accusation.slots 순서대로 칸마다 optionIds(보기가 없는 칸은 비움) · clueIds(칸의 evidenceCount 개).
            모두 맞으면 진실 엔딩으로 끝, 아니면 entry.score / entry.total 만 (어느 칸인지는 알리지 않는다).
            MYSTERY_010 아직 안 열림 · MYSTERY_011 오늘(서울) 횟수를 다 씀 · MYSTERY_006 형식이 틀림""")
    @PostMapping("/sessions/{sessionId}/accusations")
    public MysteryActionResponse accuse(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @Valid @RequestBody com.single.snsanimal.mystery.dto.MysteryAccusationRequest request) {
        java.util.List<MysteryPlay.SlotAnswer> slots = request.getSlots().stream()
                .map(s -> new MysteryPlay.SlotAnswer(s.getOptionIds(), s.getClueIds())).toList();
        return mysteryService.accuse(me.memberId(), sessionId, slots);
    }

    @Operation(summary = "히든 문제 열기 (V28)", description = "진실 엔딩을 본 판에서. 이미 열었으면 그대로. 수첩에 히든 자료가 더해진다. MYSTERY_012 열 수 없음")
    @PostMapping("/sessions/{sessionId}/hidden")
    public MysteryActionResponse openHidden(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId) {
        return mysteryService.openHidden(me.memberId(), sessionId);
    }

    @Operation(summary = "히든 문제의 답 (V28)", description = "띄어쓰기 · 끝 문장부호 무시, 횟수 제한 없음. 맞히면 session.hidden.solved 와 히든 엔딩. MYSTERY_012 열기 전")
    @PostMapping("/sessions/{sessionId}/hidden/answers")
    public MysteryActionResponse solveHidden(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                             @Valid @RequestBody com.single.snsanimal.mystery.dto.MysteryHiddenAnswerRequest request) {
        return mysteryService.solveHidden(me.memberId(), sessionId, request.getAnswer());
    }

    @Operation(summary = "사건 그림 (V30)", description = """
            session.images 에 있는 그림만 (지금 볼 수 있는 것). 주소의 그림 id 는 다시 올리면 바뀌므로 오래 캐시해도 된다.
            MYSTERY_005 볼 수 없는 그림""")
    @GetMapping("/sessions/{sessionId}/images/{imageId}")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @PathVariable Long imageId) {
        return imageResponse(mysteryService.image(me.memberId(), sessionId, imageId));
    }

    @Operation(summary = "사건 표지 (V32)", description = """
            reveal COVER 그림 (방탈출 목록의 그 부 · 사건 화면 머리). 그 사건을 시작할 수 있는 사람만.
            MYSTERY_001 없는 사건 · MYSTERY_005 표지가 없음""")
    @GetMapping("/cases/{caseId}/cover")
    public ResponseEntity<byte[]> cover(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId) {
        return imageResponse(mysteryService.cover(me.memberId(), caseId));
    }

    /** 그림 응답 (본인 판에서만 보이는 그림이라 private 캐시) */
    public static ResponseEntity<byte[]> imageResponse(MysteryImage image) {
        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.parseMediaType(image.getContentType()))
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofHours(1)).cachePrivate())
                .body(image.getData());
    }

    @Operation(summary = "걸린 시간 저장", description = "화면이 잰 시간 (다른 탭 · 설계도를 보는 동안 멈춤). 줄어들지 않고, 시작부터 지금까지를 넘지 않는다")
    @PutMapping("/sessions/{sessionId}/elapsed")
    public ResponseEntity<Void> elapsed(@AuthenticationPrincipal AuthMember me, @PathVariable Long sessionId,
                                        @Valid @RequestBody MysteryElapsedRequest request) {
        mysteryService.recordElapsed(me.memberId(), sessionId, request.getElapsedMs());
        return ResponseEntity.noContent().build();
    }
}
