package com.single.snsanimal.board;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.mystery.EndingKind;
import com.single.snsanimal.mystery.PlaySessionRepository;
import com.single.snsanimal.mystery.SessionStatus;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 게시판 접근 제어 (이력서 포인트: 진행 단계에 따라 열리는 채팅방, 스포일러 방지의 핵심). PLAN.md 5-4-1, 6장
 * - 모든 게시판: 1단계(튜토리얼)를 깬 회원만. 화면에서 메뉴만 숨기면 API 로 들어올 수 있어서 서버에서 막는다
 * - 전체 게시판: 위 조건 + ACTIVE (SecurityConfig 가 막는다)
 * - 단계별 채팅방: 그 단계에 들어간 적이 있어야 한다 (진행 중이든 깼든). 아직 못 간 단계는 볼 수 없다
 * - 후기 채팅방: 그 부를 다 깬 사람만
 * 남의 채팅방은 글 목록뿐 아니라 개별 글·댓글·좋아요도 모두 막는다 (글 id 를 알아도 접근 불가).
 */
@Component
@RequiredArgsConstructor
public class BoardAccessPolicy {

    private final StageProgressRepository stageProgressRepository;
    private final PlaySessionRepository playSessionRepository;

    public void assertCanAccess(Long memberId, BoardRef board) {
        if (!board.isMystery()) {
            assertSnsUnlocked(memberId); // 머더 미스터리 후기 방은 방탈출 튜토리얼과 상관없이 사건을 끝낸 사람이면
        }
        boolean allowed = switch (board.type()) {
            case ALL -> true;
            case STAGE -> stageProgressRepository.hasEnteredStageRoom(memberId, board.stageId());
            case REVIEW -> stageProgressRepository.hasClearedPart(memberId, board.partNo());
            case MYSTERY -> hasFinishedCase(memberId, board.caseId());
        };
        if (!allowed) {
            throw new BusinessException(ErrorCode.BOARD_ACCESS_DENIED);
        }
    }

    /** 그 사건을 한 번이라도 끝냈는지 (어떤 엔딩이든) — 머더 미스터리 후기 방 입장 조건 */
    public boolean hasFinishedCase(Long memberId, Long caseId) {
        return caseId != null && playSessionRepository.existsByMemberIdAndCaseIdAndStatus(memberId, caseId, SessionStatus.FINISHED);
    }

    /** 그 사건의 진실 엔딩을 봤는지 — 후기 방 글이 바로 보이는 조건 (아니면 가림) */
    public boolean hasSeenTruth(Long memberId, Long caseId) {
        return caseId != null && playSessionRepository.existsByMemberIdAndCaseIdAndStatusAndEndingKind(
                memberId, caseId, SessionStatus.FINISHED, EndingKind.TRUE);
    }

    /** 1단계(튜토리얼)를 깨기 전에는 어떤 게시판에도 들어갈 수 없다 */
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
     * 글이 viewer 에게 보이는지 (PLAN.md 5-5). 단계 채팅방에서 진행 중에 쓴 글은 작성자가 그 단계를 깨면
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
