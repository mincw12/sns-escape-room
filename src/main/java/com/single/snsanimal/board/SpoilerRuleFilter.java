package com.single.snsanimal.board;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.StageAnswerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 동기 스포 규칙 필터 (PLAN.md 7-1 의 1단계). 글·댓글을 저장하기 전에 정답 단어와 그 변형을 막는다.
 * 거는 낱말 = 방탈출 단계 정답(필터 전용 포함) + 사건 · 퍼즐의 스포 필터 낱말 (V35, spoiler_word)
 * - 전체 게시판: 서로 다른 진행의 사람이 함께 쓰므로 모든 테마의 낱말로 검사한다 (6-1)
 * - 방탈출 단계 방: 진행 중인 사람의 글만, 그 방의 정답으로 검사한다
 * - 함께 푸는 방: 아직 안 끝낸 사람의 글만, 그 (테마, 부)의 낱말로
 * - 관리자 방: 아직 안 끝낸 사람의 글만, 그 테마의 모든 낱말로
 * - 후기 방 · 스포글: 걸지 않음 (끝낸 사람만 들어온다 / 아직 모르는 사람에게 가린다)
 * 막힌 글은 저장하지 않고, 아무에게도 보이지 않았으므로 제재 횟수에 넣지 않는다 (7-2).
 * 돌려 말하기는 여기서 못 잡는다 → 비동기 AI 검수 (MVP 8).
 */
@Component
@RequiredArgsConstructor
public class SpoilerRuleFilter {

    private final StageAnswerRepository stageAnswerRepository;
    private final SpoilerWordRepository spoilerWordRepository;

    /** 전체 게시판: 모든 테마의 낱말 */
    public void assertNoAllBoardSpoiler(String text) {
        check(text, stageAnswerRepository.findAllAnswers(), spoilerWordRepository.findAllWords());
    }

    /** 단계 방이 아닌 채팅방: 함께 푸는 방 = 그 부, 관리자 방 = 테마 전체. 후기 방(끝낸 사람만)은 걸지 않는다 */
    public void assertNoSpoiler(ChatRoom room, String text) {
        if (room.isStage()) {
            check(text, stageAnswerRepository.findAnswersByStageId(room.getStageId()));
            return;
        }
        if (room.access() == ChatRoomAccess.FINISHED) {
            return;
        }
        Long themeId = room.getThemeId();
        if (room.isCustom()) {
            check(text, stageAnswerRepository.findAnswersByTheme(themeId, null), spoilerWordRepository.findThemeWords(themeId));
        } else {
            check(text, stageAnswerRepository.findAnswersByTheme(themeId, room.getPartNo()),
                    spoilerWordRepository.findWords(themeId, room.getPartNo()));
        }
    }

    @SafeVarargs
    private static void check(String text, List<String>... lists) {
        List<String> words = new ArrayList<>();
        for (List<String> list : lists) {
            words.addAll(list);
        }
        if (SpoilerMatcher.containsAny(text, words)) {
            throw new BusinessException(ErrorCode.SPOILER_BLOCKED);
        }
    }
}
