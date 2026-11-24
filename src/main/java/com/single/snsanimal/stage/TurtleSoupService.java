package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.dto.TurtleSoupAnswerResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 바다거북 스프 (2·4·6단계, PLAN.md 5-6). 플레이어가 예/아니오 질문을 하면 판정관이 Verdict 하나로만 답한다.
 * 진상은 판정관에게만 넘기고 응답에는 담지 않는다. 탈출은 다른 방처럼 정답 제출로 한다 (RoomService.submit).
 * 질문 횟수 제한은 [미정] — 정해지면 turtle_soup_question 을 세서 막는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TurtleSoupService {

    private final StageProgressRepository stageProgressRepository;
    private final ExpectedQuestionRepository expectedQuestionRepository;
    private final TurtleSoupQuestionRepository turtleSoupQuestionRepository;
    private final TurtleSoupJudge judge;

    /** 이 방에서 내가 한 질문과 판정 (오래된 순) */
    public List<TurtleSoupAnswerResponse> history(Long memberId) {
        StageProgress progress = currentTurtleSoup(memberId);
        return turtleSoupQuestionRepository
                .findByMemberIdAndStageIdOrderByIdAsc(memberId, progress.getStage().getId()).stream()
                .map(TurtleSoupService::toResponse)
                .toList();
    }

    /** 질문하기. 판정하지 못하면 기록하지 않고 JUDGE_UNAVAILABLE */
    @Transactional
    public TurtleSoupAnswerResponse ask(Long memberId, String question) {
        StageProgress progress = currentTurtleSoup(memberId);
        Stage stage = progress.getStage();
        String trimmed = question.strip();

        Verdict verdict = judge.judge(stage.getTruth(), expectedQuestionRepository.findByStage(stage.getId()), trimmed)
                .orElseThrow(() -> new BusinessException(ErrorCode.JUDGE_UNAVAILABLE));
        TurtleSoupQuestion saved = turtleSoupQuestionRepository.save(
                TurtleSoupQuestion.of(progress.getMember(), stage, trimmed, verdict));
        return toResponse(saved);
    }

    private StageProgress currentTurtleSoup(Long memberId) {
        StageProgress progress = stageProgressRepository.findInProgressWithStage(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NO_ROOM_IN_PROGRESS));
        if (!progress.getStage().isTurtleSoup()) {
            throw new BusinessException(ErrorCode.NOT_TURTLE_SOUP);
        }
        return progress;
    }

    private static TurtleSoupAnswerResponse toResponse(TurtleSoupQuestion q) {
        return new TurtleSoupAnswerResponse(q.getQuestion(), q.getVerdict(), q.getVerdict().getText(), q.getCreatedAt());
    }
}
