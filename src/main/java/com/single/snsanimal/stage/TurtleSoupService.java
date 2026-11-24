package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.dto.QuestionLimitResponse;
import com.single.snsanimal.stage.dto.TurtleSoupAnswerResponse;
import com.single.snsanimal.stage.dto.TurtleSoupAskResponse;
import com.single.snsanimal.stage.dto.TurtleSoupHistoryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 바다거북 스프 (2·4·6단계, PLAN.md 5-6). 플레이어가 예/아니오 질문을 하면 판정관이 Verdict 하나로만 답한다.
 * 진상은 판정관에게만 넘기고 응답에는 담지 않는다. 탈출은 다른 방처럼 정답 제출로 한다 (RoomService.submit).
 * 질문은 단계마다 하루(자정 기준) 30번. 판정하지 못한 질문은 기록하지 않으므로 세지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TurtleSoupService {

    /** 단계마다 하루에 할 수 있는 질문 수 */
    public static final int DAILY_QUESTION_LIMIT = 30;

    private final StageProgressRepository stageProgressRepository;
    private final ExpectedQuestionRepository expectedQuestionRepository;
    private final TurtleSoupQuestionRepository turtleSoupQuestionRepository;
    private final TurtleSoupJudge judge;
    private final Clock clock;

    /** 이 방에서 내가 한 질문과 판정 (오래된 순) + 오늘 남은 질문 */
    public TurtleSoupHistoryResponse history(Long memberId) {
        StageProgress progress = turtleSoup(stageProgressRepository.findInProgressWithStage(memberId));
        Long stageId = progress.getStage().getId();
        return new TurtleSoupHistoryResponse(
                turtleSoupQuestionRepository.findByMemberIdAndStageIdOrderByIdAsc(memberId, stageId).stream()
                        .map(TurtleSoupService::toResponse)
                        .toList(),
                limit(askedToday(memberId, stageId)));
    }

    /**
     * 질문하기. 진행 행을 잠그고 오늘 횟수를 센다 (동시 질문으로 30번을 넘기지 않게).
     * 횟수를 다 썼으면 QUESTION_LIMIT_EXCEEDED, 판정하지 못하면 기록하지 않고 JUDGE_UNAVAILABLE (둘 다 횟수에 안 셈)
     */
    @Transactional
    public TurtleSoupAskResponse ask(Long memberId, String question) {
        StageProgress progress = turtleSoup(stageProgressRepository.findInProgressForUpdate(memberId));
        Stage stage = progress.getStage();

        long asked = askedToday(memberId, stage.getId());
        if (asked >= DAILY_QUESTION_LIMIT) {
            throw new BusinessException(ErrorCode.QUESTION_LIMIT_EXCEEDED);
        }

        String trimmed = question.strip();
        Verdict verdict = judge.judge(stage.getTruth(), expectedQuestionRepository.findByStage(stage.getId()), trimmed)
                .orElseThrow(() -> new BusinessException(ErrorCode.JUDGE_UNAVAILABLE));
        TurtleSoupQuestion saved = turtleSoupQuestionRepository.save(
                TurtleSoupQuestion.of(progress.getMember(), stage, trimmed, verdict));
        return new TurtleSoupAskResponse(toResponse(saved), limit(asked + 1));
    }

    private StageProgress turtleSoup(Optional<StageProgress> current) {
        StageProgress progress = current.orElseThrow(() -> new BusinessException(ErrorCode.NO_ROOM_IN_PROGRESS));
        if (!progress.getStage().isTurtleSoup()) {
            throw new BusinessException(ErrorCode.NOT_TURTLE_SOUP);
        }
        return progress;
    }

    /** 오늘 0시(서울, 주입한 Clock 기준)부터 한 질문 수 */
    private long askedToday(Long memberId, Long stageId) {
        LocalDateTime midnight = LocalDate.now(clock).atStartOfDay();
        return turtleSoupQuestionRepository.countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(memberId, stageId, midnight);
    }

    private static QuestionLimitResponse limit(long asked) {
        return new QuestionLimitResponse(DAILY_QUESTION_LIMIT, (int) Math.max(0, DAILY_QUESTION_LIMIT - asked));
    }

    private static TurtleSoupAnswerResponse toResponse(TurtleSoupQuestion q) {
        return new TurtleSoupAnswerResponse(q.getQuestion(), q.getVerdict(), q.getVerdict().getText(), q.getCreatedAt());
    }
}
