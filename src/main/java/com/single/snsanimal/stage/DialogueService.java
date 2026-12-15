package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.dto.DialogueResponse;
import com.single.snsanimal.stage.dto.SuggestionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 뮤즈와의 대화 (PLAN.md 5-7). 1단계 튜토리얼은 AI 없이 대본으로만 진행한다.
 * 플레이어가 글자를 치면 화면이 지금 단계의 선택지(replies)를 자동완성으로 제안하고, 하나를 고르면 다음 단계로 간다.
 * 서버는 지금 단계까지의 대사만 내려준다 — 대본 뒷부분(튜토리얼은 정답이 들어 있다)은 미리 보내지 않는다.
 * 3·5단계의 일부 AI 대화(MVP 5-2)도 이 틀 위에 얹는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DialogueService {

    static final String NICKNAME_TOKEN = "{nickname}";

    private final StageProgressRepository stageProgressRepository;
    private final StageDialogueLineRepository stageDialogueLineRepository;

    public DialogueResponse current(Long memberId) {
        StageProgress progress = stageProgressRepository.findInProgressWithStage(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NO_ROOM_IN_PROGRESS));
        RoomGate.assertOpen(progress);
        return view(progress, script(progress));
    }

    /** 지금 단계의 선택지 중 하나를 고르고 다음 단계로 간다 */
    @Transactional
    public DialogueResponse reply(Long memberId, int replyIndex) {
        StageProgress progress = stageProgressRepository.findInProgressForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NO_ROOM_IN_PROGRESS));
        RoomGate.assertOpen(progress);
        DialogueScript script = script(progress);
        if (script.isEmpty()) {
            throw new BusinessException(ErrorCode.NO_DIALOGUE);
        }
        DialogueScript.Step step = script.steps().get(script.clamp(progress.getDialogueStep()));
        if (step.isEnd()) {
            throw new BusinessException(ErrorCode.DIALOGUE_FINISHED);
        }
        if (replyIndex < 0 || replyIndex >= step.replies().size()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        progress.advanceDialogue();
        return view(progress, script);
    }

    private DialogueScript script(StageProgress progress) {
        return DialogueScript.from(stageDialogueLineRepository.findByStage(progress.getStage().getId()));
    }

    private static DialogueResponse view(StageProgress progress, DialogueScript script) {
        if (script.isEmpty()) {
            return new DialogueResponse(0, 0, List.of(), List.of(), true);
        }
        int step = script.clamp(progress.getDialogueStep());
        String nickname = progress.getMember().getNickname();
        List<List<String>> museLines = script.steps().subList(0, step + 1).stream()
                .map(s -> s.muse().stream().map(line -> line.replace(NICKNAME_TOKEN, nickname)).toList())
                .toList();
        DialogueScript.Step current = script.steps().get(step);
        List<SuggestionResponse> replies = current.replies().stream()
                .map(r -> new SuggestionResponse(r.text(), r.keywords()))
                .toList();
        return new DialogueResponse(script.steps().size(), step, museLines, replies, current.isEnd());
    }
}
