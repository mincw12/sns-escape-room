package com.single.snsanimal.board;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.StageAnswerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 동기 스포 규칙 필터 (PLAN.md 7-1 의 1단계). 글·댓글을 저장하기 전에 정답 단어와 그 변형을 막는다.
 * - 전체 게시판: 서로 다른 단계의 사람이 함께 쓰므로 모든 방의 정답으로 검사한다 (6-1)
 * - 방 게시판(1부 채팅방): 그 방의 정답으로 검사한다
 * 막힌 글은 저장하지 않고, 아무에게도 보이지 않았으므로 제재 횟수에 넣지 않는다 (7-2).
 * 돌려 말하기는 여기서 못 잡는다 → 비동기 AI 검수 (MVP 8).
 */
@Component
@RequiredArgsConstructor
public class SpoilerRuleFilter {

    private final StageAnswerRepository stageAnswerRepository;

    /** @param boardStageId 글이 있는(쓸) 게시판의 방 id. null = 전체 게시판 */
    public void assertNoSpoiler(Long boardStageId, String text) {
        List<String> answers = boardStageId == null
                ? stageAnswerRepository.findAllAnswers()
                : stageAnswerRepository.findAnswersByStageId(boardStageId);
        if (SpoilerMatcher.containsAny(text, answers)) {
            throw new BusinessException(ErrorCode.SPOILER_BLOCKED);
        }
    }
}
