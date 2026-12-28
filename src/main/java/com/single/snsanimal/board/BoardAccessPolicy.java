package com.single.snsanimal.board;

import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.mystery.EndingKind;
import com.single.snsanimal.mystery.MysteryCase;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import com.single.snsanimal.mystery.PlaySessionRepository;
import com.single.snsanimal.mystery.SessionStatus;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 게시판 접근 제어 (이력서 포인트: 진행에 따라 열리는 채팅방, 스포일러 방지의 핵심). PLAN.md 5-4-1, 6장
 * - 전체 게시판: 1단계(튜토리얼)를 깬 회원만 (+ ACTIVE, SecurityConfig). 화면에서 메뉴만 숨기면 API 로 들어올 수 있어서 서버에서 막는다
 * - 채팅방: 방의 입장 조건(ChatRoom.access) × 테마 종류로 정한다. 숨긴 방은 아무도 못 들어간다
 *   단계 방(방탈출)       — 튜토리얼을 깬 회원 중 그 단계에 들어간 적이 있는 사람 (진행 중이든 깼든)
 *   STARTED (함께 푸는 방) — 테마를 시작한 사람: 방탈출 = 튜토리얼을 깸, 머더 미스터리 = 사건 시작, 퍼즐 = 퍼즐 시작
 *   FINISHED (후기 방)    — 테마를 끝낸 사람: 방탈출 = 그 부를 다 깸, 머더 미스터리 = 엔딩을 봄, 퍼즐 = 다 깸
 *   ANYONE                — 방탈출 튜토리얼을 깬 누구나
 *   방탈출 테마의 방과 ANYONE 방은 튜토리얼 전이면 SNS_LOCKED, 머더 미스터리 · 퍼즐 방은 튜토리얼과 상관없다
 * - 스포글: 단계 방 = 그 단계를 깬 뒤에 쓴 글, 끝낸 사람만 있는 방 = 머더 미스터리만 늘 스포,
 *   시작한 사람 · 누구나 방 = 테마를 끝낸 사람이 쓴 글. 답을 아는 사람(knowsAnswer)과 쓴 사람에게는 가리지 않는다
 * 남의 채팅방은 글 목록뿐 아니라 개별 글·댓글·좋아요도 모두 막는다 (글 id 를 알아도 접근 불가).
 */
@Component
@RequiredArgsConstructor
public class BoardAccessPolicy {

    private final StageProgressRepository stageProgressRepository;
    private final PlaySessionRepository playSessionRepository;
    private final MysteryCaseRepository mysteryCaseRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final com.single.snsanimal.escape.ThemeAccess themeAccess;

    public void assertCanAccess(Long memberId, BoardRef board) {
        if (board.isAll()) {
            assertSnsUnlocked(memberId);
            return;
        }
        ChatRoom room = board.room();
        if (room.themeKind() == ThemeKind.ESCAPE || room.access() == ChatRoomAccess.ANYONE) {
            assertSnsUnlocked(memberId);
        }
        if (!canEnter(memberId, room)) {
            throw new BusinessException(ErrorCode.BOARD_ACCESS_DENIED);
        }
    }

    /** 이 채팅방에 들어갈 수 있는지 (방탈출 방 · 누구나 방은 튜토리얼을 깼는지도 본다) */
    public boolean canEnter(Long memberId, ChatRoom room) {
        if (room.isHidden() || (room.getTheme().isHidden() && !themeAccess.isTester(memberId))) {
            return false; // 숨긴 방 · 숨긴 테마(V27, 관리자 · 테스트 계정은 들어간다)
        }
        if (room.isStage()) {
            return stageProgressRepository.hasClearedTutorial(memberId)
                    && stageProgressRepository.hasEnteredStageRoom(memberId, room.getStageId());
        }
        return switch (room.access()) {
            case ANYONE -> stageProgressRepository.hasClearedTutorial(memberId);
            case STARTED -> hasStarted(memberId, room);
            case FINISHED -> (room.themeKind() != ThemeKind.ESCAPE || stageProgressRepository.hasClearedTutorial(memberId))
                    && hasFinished(memberId, room);
        };
    }

    /** 그 방의 테마를 시작했는지 (방탈출은 튜토리얼을 깼는지) */
    public boolean hasStarted(Long memberId, ChatRoom room) {
        return switch (room.themeKind()) {
            case ESCAPE -> partCaseId(room) instanceof Long caseId // 사건이 붙은 부(V29)의 방: 그 사건을 시작했는지
                    ? playSessionRepository.existsByMemberIdAndCaseId(memberId, caseId)
                    : stageProgressRepository.hasClearedTutorial(memberId);
            case MYSTERY -> chatRoomRepository.hasStartedMystery(memberId, room.getThemeId());
            case PUZZLE -> chatRoomRepository.hasStartedPuzzle(memberId, room.getThemeId());
        };
    }

    /** 그 방의 테마를 끝냈는지 (방탈출은 방의 부를 다 깼는지, 머더 미스터리는 어떤 엔딩이든) */
    public boolean hasFinished(Long memberId, ChatRoom room) {
        return switch (room.themeKind()) {
            case ESCAPE -> partCaseId(room) instanceof Long caseId // 사건이 붙은 부(V29): 그 사건을 끝냈는지
                    ? hasFinishedCase(memberId, caseId)
                    : stageProgressRepository.hasClearedPart(memberId, room.getPartNo());
            case MYSTERY -> hasFinishedCase(memberId, caseIdOf(room));
            case PUZZLE -> chatRoomRepository.hasClearedPuzzle(memberId, room.getThemeId());
        };
    }

    /** 답을 아는지 = 그 방의 스포글을 가리지 않아도 되는지. 머더 미스터리는 진실 엔딩을 봤을 때만 */
    public boolean knowsAnswer(Long memberId, ChatRoom room) {
        return caseIdOf(room) != null ? hasSeenTruth(memberId, room) : hasFinished(memberId, room);
    }

    /**
     * 이 사람이 지금 이 방에 쓰면 스포글인지 (글 · 댓글 공통).
     * 단계 방 = 그 단계를 깼으면, 끝낸 사람만 있는 방 = 머더 미스터리만 늘, 시작한 사람 · 누구나 방 = 테마를 끝냈으면
     */
    public boolean writesSpoiler(Long memberId, ChatRoom room) {
        if (room.isStage()) {
            return hasCleared(memberId, room.getStageId());
        }
        if (room.access() == ChatRoomAccess.FINISHED) {
            return caseIdOf(room) != null; // 사건의 후기 방은 늘 스포 (진실을 본 사람에게만 바로 보인다)
        }
        return hasFinished(memberId, room);
    }

    /** 그 사건을 한 번이라도 끝냈는지 (어떤 엔딩이든) */
    public boolean hasFinishedCase(Long memberId, Long caseId) {
        return caseId != null && playSessionRepository.existsByMemberIdAndCaseIdAndStatus(memberId, caseId, SessionStatus.FINISHED);
    }

    /** 그 방의 사건(머더 미스터리)에서 진실 엔딩을 봤는지 */
    public boolean hasSeenTruth(Long memberId, ChatRoom room) {
        Long caseId = caseIdOf(room);
        return caseId != null && playSessionRepository.existsByMemberIdAndCaseIdAndStatusAndEndingKind(
                memberId, caseId, SessionStatus.FINISHED, EndingKind.TRUE);
    }

    /** 방의 머더 미스터리 사건: 머더 미스터리 테마의 방, 또는 방탈출 테마의 사건이 붙은 부의 방 (V29). 아니면 null */
    private Long caseIdOf(ChatRoom room) {
        if (room.themeKind() == ThemeKind.ESCAPE) {
            return partCaseId(room);
        }
        if (room.themeKind() != ThemeKind.MYSTERY) {
            return null;
        }
        return mysteryCaseRepository.findByThemeIdAndPartNoIsNull(room.getThemeId()).map(MysteryCase::getId).orElse(null);
    }

    /** 방탈출 테마에서 사건이 붙은 부(V29)의 함께 푸는 방 · 후기 방이면 그 사건 id (단계 방 · 관리자 방은 null) */
    private Long partCaseId(ChatRoom room) {
        if (room.themeKind() != ThemeKind.ESCAPE || room.isStage() || room.isCustom()) {
            return null;
        }
        return mysteryCaseRepository.findByThemeIdAndPartNo(room.getThemeId(), room.getPartNo())
                .map(MysteryCase::getId).orElse(null);
    }

    /** 1단계(튜토리얼)를 깨기 전에는 전체 게시판 · 방탈출 채팅방에 들어갈 수 없다 */
    public void assertSnsUnlocked(Long memberId) {
        if (!stageProgressRepository.hasClearedTutorial(memberId)) {
            throw new BusinessException(ErrorCode.SNS_LOCKED);
        }
    }

    /** 이 단계를 깼는지 (깬 뒤에 쓰는 글은 스포글, 깬 사람에게는 스포글을 가리지 않는다) */
    public boolean hasCleared(Long memberId, Long stageId) {
        return stageProgressRepository.existsByMemberIdAndStageIdAndStatus(
                memberId, stageId, StageProgressStatus.ESCAPED);
    }

    /**
     * 글이 viewer 에게 보이는지 (PLAN.md 5-5). 단계 방에서 진행 중에 쓴 글은 작성자가 그 단계를 깨면
     * 다른 사람에게 숨겨진다. 스포글(깬 뒤에 쓴 글)과 내 글은 보인다. 다른 게시판 글은 항상 보인다.
     */
    public boolean isVisible(Post post, Long viewerId) {
        if (!post.boardRef().isStage() || post.isSpoiler() || post.isWrittenBy(viewerId)) {
            return true;
        }
        return stageProgressRepository.existsByMemberIdAndStageIdAndStatus(
                post.getMember().getId(), post.getBoardStageId(), StageProgressStatus.IN_PROGRESS);
    }
}
