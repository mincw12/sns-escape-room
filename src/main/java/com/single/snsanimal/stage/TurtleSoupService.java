package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.dto.QuestionLimitResponse;
import com.single.snsanimal.stage.dto.SuggestionResponse;
import com.single.snsanimal.stage.dto.TurtleSoupAnswerResponse;
import com.single.snsanimal.stage.dto.TurtleSoupAskResponse;
import com.single.snsanimal.stage.dto.TurtleSoupHistoryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 바다거북 스프 (2·4·6단계, PLAN.md 5-6). 플레이어가 예/아니오 질문을 하면 판정관이 Verdict 하나로만 답한다.
 * 진상은 판정관에게만 넘기고 질문 응답에는 담지 않는다. 탈출은 다른 방처럼 정답 제출로 하고, 맞히면 그 응답에서 진상을 공개한다 (RoomService.submit).
 *
 * 두 가지 방이 있다.
 * - 보통 방 (4·6단계): 자유롭게 질문한다. 단계마다 하루(자정 기준) 30번. 판정하지 못한 질문은 기록하지 않으므로 세지 않는다
 * - 질문 자동완성 방 (stage.questionAutocomplete, 2단계 = 질문 연습 방): 예상 질문표의 '열린' 질문만 할 수 있다.
 *   처음에는 부모가 없는 질문만 열려 있고, 질문을 하면 그 질문을 부모로 둔 질문이 열린다 (연쇄 해금).
 *   목록을 통째로 보여 주면 질문 글만 읽어도 답이 보이기 때문이다. AI 를 쓰지 않고, 하루 질문 제한도 없다.
 *   아직 안 열린 질문은 그대로 쳐도 받지 않는다 (목록 밖 질문과 같은 오류 — 그런 질문이 있는지도 알리지 않는다).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TurtleSoupService {

    /** 보통 방에서 단계마다 하루에 할 수 있는 질문 수 */
    public static final int DAILY_QUESTION_LIMIT = 30;

    /** 답하는 이 (1부 작업명세 2-1): 질문 연습 방(2단계)은 뮤즈, 보통 방(4·6단계)은 뮤즈가 만든 AI 판정관 */
    static final String MUSE = "뮤즈";
    static final String JUDGE = "판정관 ver.3";

    private final StageProgressRepository stageProgressRepository;
    private final ExpectedQuestionRepository expectedQuestionRepository;
    private final TurtleSoupQuestionRepository turtleSoupQuestionRepository;
    private final TurtleSoupJudge judge;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    /** 이 방에서 내가 한 질문과 판정 (오래된 순) + 오늘 남은 질문 (자동완성 방은 null) + 지금 물을 수 있는 질문 (자동완성 방만) */
    public TurtleSoupHistoryResponse history(Long memberId) {
        StageProgress progress = turtleSoup(stageProgressRepository.findInProgressWithStage(memberId));
        RoomGate.assertOpen(progress);
        Stage stage = progress.getStage();
        List<TurtleSoupQuestion> asked = asked(memberId, stage.getId());
        List<TurtleSoupAnswerResponse> answers = asked.stream().map(TurtleSoupService::toResponse).toList();
        if (stage.isQuestionAutocomplete()) {
            List<ExpectedQuestion> table = expectedQuestionRepository.findByStage(stage.getId());
            return new TurtleSoupHistoryResponse(answers, null, true, available(table, asked), MUSE);
        }
        return new TurtleSoupHistoryResponse(answers, limit(askedToday(memberId, stage.getId())), false, List.of(), JUDGE);
    }

    /**
     * 질문하기. 진행 행을 잠그고 처리한다 (동시 질문으로 30번을 넘기지 않게).
     * - 보통 방: 횟수를 다 썼으면 QUESTION_LIMIT_EXCEEDED, 판정하지 못하면 기록하지 않고 JUDGE_UNAVAILABLE (둘 다 횟수에 안 셈)
     * - 자동완성 방: 열린 질문이 아니면 QUESTION_NOT_AVAILABLE (기록하지 않음). 판정은 예상 질문표 그대로
     */
    @Transactional
    public TurtleSoupAskResponse ask(Long memberId, String question) {
        StageProgress progress = turtleSoup(stageProgressRepository.findInProgressForUpdate(memberId));
        RoomGate.assertOpen(progress);
        Stage stage = progress.getStage();
        String trimmed = question.strip();
        return stage.isQuestionAutocomplete()
                ? askFromList(progress, stage, memberId, trimmed)
                : askFreely(progress, stage, memberId, trimmed);
    }

    private TurtleSoupAskResponse askFreely(StageProgress progress, Stage stage, Long memberId, String question) {
        long asked = askedToday(memberId, stage.getId());
        if (asked >= DAILY_QUESTION_LIMIT) {
            throw new BusinessException(ErrorCode.QUESTION_LIMIT_EXCEEDED);
        }
        Verdict verdict = judge.judge(stage.getTruth(), expectedQuestionRepository.findByStage(stage.getId()), question)
                .orElseThrow(() -> new BusinessException(ErrorCode.JUDGE_UNAVAILABLE));
        TurtleSoupQuestion saved = turtleSoupQuestionRepository.save(
                TurtleSoupQuestion.of(progress.getMember(), stage, question, verdict));
        events.publishEvent(new QuestionAskedEvent(memberId, LocalDateTime.now(clock)));
        return new TurtleSoupAskResponse(toResponse(saved), limit(asked + 1), List.of());
    }

    private TurtleSoupAskResponse askFromList(StageProgress progress, Stage stage, Long memberId, String question) {
        List<ExpectedQuestion> table = expectedQuestionRepository.findByStage(stage.getId());
        List<TurtleSoupQuestion> asked = asked(memberId, stage.getId());
        String normalized = ExpectedQuestionJudge.normalizeQuestion(question);
        Set<Integer> opened = openedSeqs(table, asked);
        ExpectedQuestion matched = table.stream()
                .filter(q -> opened.contains(q.getSeq()))
                .filter(q -> ExpectedQuestionJudge.normalizeQuestion(q.getQuestion()).equals(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.QUESTION_NOT_AVAILABLE));

        // 목록의 문장 그대로 기록한다 (띄어쓰기·문장부호가 달라도 같은 질문으로 친다)
        TurtleSoupQuestion saved = turtleSoupQuestionRepository.save(
                TurtleSoupQuestion.of(progress.getMember(), stage, matched.getQuestion(), matched.getVerdict()));
        events.publishEvent(new QuestionAskedEvent(memberId, LocalDateTime.now(clock)));
        List<TurtleSoupQuestion> askedNow = new ArrayList<>(asked);
        askedNow.add(saved);
        return new TurtleSoupAskResponse(toResponse(saved), null, available(table, askedNow));
    }

    /** 열린 질문의 seq: 부모가 없거나, 부모 질문을 이미 물었다 */
    static Set<Integer> openedSeqs(List<ExpectedQuestion> table, List<TurtleSoupQuestion> asked) {
        Set<Integer> askedSeqs = askedSeqs(table, asked);
        return table.stream()
                .filter(q -> q.getParentSeq() == null || askedSeqs.contains(q.getParentSeq()))
                .map(ExpectedQuestion::getSeq)
                .collect(Collectors.toSet());
    }

    /** 지금 물을 수 있는 질문 글과 열쇠 낱말 (열렸고 아직 묻지 않은 것, 표 순서대로). 판정은 담지 않는다 */
    static List<SuggestionResponse> available(List<ExpectedQuestion> table, List<TurtleSoupQuestion> asked) {
        Set<Integer> opened = openedSeqs(table, asked);
        Set<Integer> askedSeqs = askedSeqs(table, asked);
        return table.stream()
                .filter(q -> opened.contains(q.getSeq()) && !askedSeqs.contains(q.getSeq()))
                .map(q -> new SuggestionResponse(q.getQuestion(), q.keywordList()))
                .toList();
    }

    /** 이미 물은 질문의 seq (기록된 질문 글을 표의 질문과 같은 규칙으로 맞춘다) */
    private static Set<Integer> askedSeqs(List<ExpectedQuestion> table, List<TurtleSoupQuestion> asked) {
        Set<String> askedTexts = asked.stream()
                .map(q -> ExpectedQuestionJudge.normalizeQuestion(q.getQuestion()))
                .collect(Collectors.toSet());
        return table.stream()
                .filter(q -> askedTexts.contains(ExpectedQuestionJudge.normalizeQuestion(q.getQuestion())))
                .map(ExpectedQuestion::getSeq)
                .collect(Collectors.toSet());
    }

    private List<TurtleSoupQuestion> asked(Long memberId, Long stageId) {
        return turtleSoupQuestionRepository.findByMemberIdAndStageIdOrderByIdAsc(memberId, stageId);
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
