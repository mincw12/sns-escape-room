package com.single.snsanimal.board;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 게시판 접근 제어 (이력서 포인트: 단계 기준 접근 제어, 스포일러 방지의 핵심).
 * - 모든 게시판: 1단계(튜토리얼)를 깬 회원만 (PLAN.md 5-4-1). 화면에서 메뉴만 숨기면 API 로 들어올 수 있어서 서버에서 막는다
 * - 전체 게시판 (stageId == null): 위 조건 + ACTIVE. ACTIVE 여부는 SecurityConfig 가 이미 막는다
 * - 방 게시판: 지금 그 방을 진행 중(IN_PROGRESS)이어야 한다.
 *   탈출한 방(ESCAPED)에는 다시 들어갈 수 없고, 아직 못 간 방에도 들어갈 수 없다 (PLAN.md 5-4)
 * 남의 방 게시판은 글 목록뿐 아니라 개별 글·댓글·좋아요도 모두 막는다 (글 id 를 알아도 접근 불가).
 * 글쓰기는 DB 복합 FK post(member_id, stage_id) → stage_progress 로도 한 번 더 막힌다 (들어간 적 없는 방).
 */
@Component
@RequiredArgsConstructor
public class BoardAccessPolicy {

    private final StageProgressRepository stageProgressRepository;

    /** @param stageId 방 게시판의 방 id. null = 전체 게시판 */
    public void assertCanAccess(Long memberId, Long stageId) {
        assertSnsUnlocked(memberId);
        if (stageId == null) {
            return;
        }
        if (!isInProgress(memberId, stageId)) {
            throw new BusinessException(ErrorCode.BOARD_ACCESS_DENIED);
        }
    }

    /** 1단계(튜토리얼)를 깨기 전에는 어떤 게시판에도 들어갈 수 없다 */
    public void assertSnsUnlocked(Long memberId) {
        if (!stageProgressRepository.hasClearedTutorial(memberId)) {
            throw new BusinessException(ErrorCode.SNS_LOCKED);
        }
    }

    /**
     * 방 게시판 글이 다른 사람에게 보이는지: 작성자가 아직 그 방에 있어야 한다.
     * 탈출하면 그 방에 쓴 글은 숨겨진다 (PLAN.md 5-5). 전체 게시판 글은 항상 보인다.
     */
    public boolean isVisible(Long authorId, Long stageId) {
        return stageId == null || isInProgress(authorId, stageId);
    }

    private boolean isInProgress(Long memberId, Long stageId) {
        return stageProgressRepository.existsByMemberIdAndStageIdAndStatus(
                memberId, stageId, StageProgressStatus.IN_PROGRESS);
    }
}
