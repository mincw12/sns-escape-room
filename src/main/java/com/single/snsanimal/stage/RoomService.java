package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.dto.AnswerResultResponse;
import com.single.snsanimal.stage.dto.AttemptStatusResponse;
import com.single.snsanimal.stage.dto.HintsResponse;
import com.single.snsanimal.stage.dto.InscriptionTileResponse;
import com.single.snsanimal.stage.dto.RoomImageResponse;
import com.single.snsanimal.stage.dto.RoomResponse;
import com.single.snsanimal.stage.dto.StageResponse;
import com.single.snsanimal.stage.dto.StageWordResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 방탈출: 지금 있는 방 조회 + 정답 제출 + 힌트 (PLAN.md 5-2, 5-3).
 * 정답·진상은 어떤 응답에도 담지 않는다. 맞혔는지와 남은 횟수만 알려준다.
 * 뮤즈와의 대화는 DialogueService, 바다거북 스프 질문은 TurtleSoupService.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoomService {

    private static final String IMAGE_URL = "/api/rooms/current/images/";
    /** 빈칸 하나에 낼 수 있는 글자 수 */
    static final int MAX_BLANK_LENGTH = 50;

    private final StageProgressRepository stageProgressRepository;
    private final StageRepository stageRepository;
    private final StageAnswerRepository stageAnswerRepository;
    private final AnswerAttemptRepository answerAttemptRepository;
    private final StageHintRepository stageHintRepository;
    private final StageDialogueLineRepository stageDialogueLineRepository;
    private final StageImageStorage imageStorage;
    private final InventoryService inventoryService;
    private final StageWordRepository stageWordRepository;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    /** 지금 진행 중인 방, 문제, 뮤즈의 말, 남은 시도, 연 힌트. 모든 방을 탈출했으면 빈 응답 */
    public RoomResponse currentRoom(Long memberId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return stageProgressRepository.findInProgressWithStage(memberId)
                .map(progress -> {
                    Stage stage = progress.getStage();
                    if (RoomGate.isClosedFor(stage, progress.getMember())) {
                        // 준비 중인 방: 어느 방인지만 알려 주고 문제 · 힌트 · 그림은 내려주지 않는다
                        return RoomResponse.preparing(StageResponse.of(stage));
                    }
                    return new RoomResponse(
                            StageResponse.of(stage),
                            stage.getPuzzle(),
                            stage.getQuestion(),
                            stage.getMuseIntro(),
                            attemptStatus(progress, usedInWindow(progress, now), now),
                            hints(progress),
                            stageDialogueLineRepository.existsByStageId(stage.getId()),
                            images(stage.getId()),
                            stage.getAnswerTemplate(),
                            stageWordRepository.findByStage(stage.getId()).stream()
                                    .map(w -> new StageWordResponse(w.getWord(), w.getAngle()))
                                    .toList(),
                            inscription(stage),
                            stage.isPreparing(),
                            numericBlanks(stage));
                })
                .orElseGet(RoomResponse::allCleared);
    }

    /** 허용 표현이 모두 숫자인 빈칸 번호 (예: "{1}시 {2}분" → [1, 2]). 빈칸 정답 방이 아니면 빈 목록 */
    private List<Integer> numericBlanks(Stage stage) {
        if (!stage.hasAnswerTemplate()) {
            return List.of();
        }
        Map<Integer, List<String>> byBlank = stageAnswerRepository.findBlankAnswers(stage.getId()).stream()
                .collect(Collectors.groupingBy(StageAnswerRepository.BlankAnswer::getBlankNo, java.util.TreeMap::new,
                        Collectors.mapping(StageAnswerRepository.BlankAnswer::getAnswer, Collectors.toList())));
        return byBlank.entrySet().stream()
                .filter(e -> !e.getValue().isEmpty() && e.getValue().stream().allMatch(a -> a.matches("\\d+")))
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * 정답 제출.
     * 1. 진행 중인 방을 잠근다 (동시 제출로 10번을 넘기지 않게)
     * 2. 정답이 아직 등록되지 않은 방, 대화를 끝내지 않은 튜토리얼, 횟수를 다 쓴 경우는 기록 없이 거절한다
     * 3. 열린 구간이 없으면 지금부터 1시간 구간을 시작하고, 제출을 기록한다
     * 4. 맞혔으면 지금 방을 탈출하고 다음 방에 들어간다
     */
    @Transactional
    public AnswerResultResponse submit(Long memberId, String submitted) {
        return submit(memberId, submitted, null);
    }

    /**
     * 정답 제출. 빈칸 정답 방(stage.answerTemplate)이면 blanks 로, 아니면 answer 로 판정한다.
     * 빈칸 방은 빈칸 수만큼 모두 채워야 하고, 빈칸마다 허용 표현 중 하나면 맞다 (모든 빈칸이 맞아야 정답).
     */
    @Transactional
    public AnswerResultResponse submit(Long memberId, String answer, List<String> blanks) {
        boolean hasBlanks = blanks != null && blanks.stream().anyMatch(b -> !AnswerNormalizer.normalize(b).isEmpty());
        if (AnswerNormalizer.normalize(answer).isEmpty() && !hasBlanks) {
            throw new BusinessException(ErrorCode.INVALID_INPUT); // 공백뿐인 입력은 횟수를 깎지 않는다
        }

        StageProgress progress = lockCurrent(memberId);
        RoomGate.assertOpen(progress); // 준비 중인 방은 일반 회원이 못 쓴다
        Stage stage = progress.getStage();
        Judged judged = stage.hasAnswerTemplate() ? judgeBlanks(stage, blanks) : judgeWhole(stage, answer);

        // 튜토리얼은 정답을 대화 끝에 알려 준다 → 대화를 끝내야 낼 수 있다 (PLAN.md 5-7)
        if (stage.getStageType() == StageType.TUTORIAL && !dialogueFinished(progress)) {
            throw new BusinessException(ErrorCode.TUTORIAL_NOT_FINISHED);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        int used = usedInWindow(progress, now);
        if (used >= StageProgress.MAX_ATTEMPTS) {
            throw new BusinessException(ErrorCode.ATTEMPTS_EXCEEDED);
        }

        progress.startWindowIfClosed(now);
        answerAttemptRepository.save(AnswerAttempt.of(progress.getMember(), stage, judged.submitted(), judged.correct()));

        if (!judged.correct()) {
            return new AnswerResultResponse(false, attemptStatus(progress, used + 1, now), null, null, null, null);
        }
        StageResponse next = escape(progress, stage, now);
        // 업적 등은 이 이벤트를 받아서 처리한다 (같은 트랜잭션)
        events.publishEvent(new StageEscapedEvent(memberId, stage.getPartNo(), stage.getStageNo(), next == null, now));
        // 보상은 따로 저장하지 않는다: 탈출 기록이 곧 보관함이다. 화면 알림(토스트)용으로 무엇을 받았는지만 알려 준다
        // 진상은 맞힌 사람에게만, 이 응답에서 처음 공개한다 (1부 작업명세 2-3)
        // 퍼즐 방(3·5단계)은 같은 칸에 해독문이 있다. 마찬가지로 맞힌 이 응답에서만 공개한다
        String truth = stage.isTurtleSoup() || stage.hasInscription() ? stage.getTruth() : null;
        return new AnswerResultResponse(true, null, stage.getMuseSolved(), next, inventoryService.rewardOf(stage), truth);
    }

    /** 판정 결과. submitted = 제출 기록에 남길 원문 */
    private record Judged(String submitted, boolean correct) {
    }

    /** 정답 한 줄. 필터 전용 단어·빈칸 표현은 정답이 아니다 */
    private Judged judgeWhole(Stage stage, String answer) {
        String normalized = AnswerNormalizer.normalize(answer);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        List<String> answers = stageAnswerRepository.findAcceptedAnswers(stage.getId());
        if (answers.isEmpty()) {
            throw new BusinessException(ErrorCode.ANSWER_NOT_READY);
        }
        return new Judged(answer, answers.contains(normalized));
    }

    /** 빈칸 정답. 빈칸 수가 다르거나 빈 칸이 있으면 횟수를 깎지 않고 거절한다 */
    private Judged judgeBlanks(Stage stage, List<String> blanks) {
        int count = AnswerTemplate.blankCount(stage.getAnswerTemplate());
        if (blanks == null || blanks.size() != count
                || blanks.stream().anyMatch(b -> b == null || b.length() > MAX_BLANK_LENGTH
                || AnswerNormalizer.normalize(b).isEmpty())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Map<Integer, Set<String>> accepted = stageAnswerRepository.findBlankAnswers(stage.getId()).stream()
                .collect(Collectors.groupingBy(StageAnswerRepository.BlankAnswer::getBlankNo,
                        Collectors.mapping(StageAnswerRepository.BlankAnswer::getAnswer, Collectors.toSet())));
        boolean correct = true;
        for (int i = 0; i < count; i++) {
            Set<String> forBlank = accepted.get(i + 1);
            if (forBlank == null || forBlank.isEmpty()) {
                throw new BusinessException(ErrorCode.ANSWER_NOT_READY);
            }
            correct &= forBlank.contains(AnswerNormalizer.normalize(blanks.get(i)));
        }
        String submitted = blanks.stream().map(String::strip).collect(Collectors.joining(" / "));
        if (submitted.length() > AnswerAttempt.MAX_SUBMITTED_LENGTH) {
            submitted = submitted.substring(0, AnswerAttempt.MAX_SUBMITTED_LENGTH);
        }
        return new Judged(submitted, correct);
    }

    /** 힌트를 하나 더 연다 (앞에서부터). 연 힌트 전부를 돌려준다 */
    @Transactional
    public HintsResponse openHint(Long memberId) {
        StageProgress progress = lockCurrent(memberId);
        RoomGate.assertOpen(progress);
        List<String> all = stageHintRepository.findTexts(progress.getStage().getId());
        if (progress.getHintsOpened() >= all.size()) {
            throw new BusinessException(ErrorCode.NO_MORE_HINTS);
        }
        progress.openHint();
        return new HintsResponse(all.size(), all.subList(0, progress.getHintsOpened()));
    }

    /**
     * 지금 있는 방의 이미지 한 장. 다른 방(탈출한 방, 아직 못 간 방)의 이미지는 seq 를 알아도 받을 수 없다 —
     * 방 번호를 받지 않고 진행 중인 방에서만 찾는다.
     */
    public StageImageStorage.Content image(Long memberId, int seq) {
        StageProgress progress = stageProgressRepository.findInProgressWithStage(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NO_ROOM_IN_PROGRESS));
        RoomGate.assertOpen(progress);
        if (seq < 1 || seq > StageImage.MAX_PER_STAGE) {
            throw new BusinessException(ErrorCode.IMAGE_NOT_FOUND);
        }
        return imageStorage.findContent(progress.getStage().getId(), seq)
                .orElseThrow(() -> new BusinessException(ErrorCode.IMAGE_NOT_FOUND));
    }

    /** 해독할 글: 묶음 → 줄 → 그림 칸 (그림 id 와 모서리 표시만). 없으면 빈 목록 */
    private static List<List<List<InscriptionTileResponse>>> inscription(Stage stage) {
        if (!stage.hasInscription()) {
            return List.of();
        }
        return Inscription.parse(stage.getInscription()).blocks().stream()
                .map(block -> block.stream()
                        .map(line -> line.stream()
                                .map(t -> new InscriptionTileResponse(t.icon(), t.mark() == null ? null : t.mark().code()))
                                .toList())
                        .toList())
                .toList();
    }

    private List<RoomImageResponse> images(Long stageId) {
        return imageStorage.findInfos(stageId).stream()
                .map(i -> new RoomImageResponse(i.getSeq(), i.getAltText(), IMAGE_URL + i.getSeq() + "?v=" + i.getId()))
                .toList();
    }

    /** 지금 방을 탈출하고 같은 부의 다음 방에 들어간다. 들어간 방을 돌려주고, 부의 마지막 방이었으면 null */
    private StageResponse escape(StageProgress progress, Stage stage, LocalDateTime now) {
        progress.escape(now);
        // 회원당 진행 중인 방은 하나(DB UNIQUE). Hibernate 는 flush 때 INSERT 를 UPDATE 보다 먼저 보내므로,
        // 탈출(UPDATE)을 먼저 DB 에 반영한 뒤 다음 방(INSERT)을 저장해야 UNIQUE 에 걸리지 않는다.
        stageProgressRepository.flush();

        return stageRepository.findFirstByPartNoAndStageNoGreaterThanOrderByStageNoAsc(stage.getPartNo(), stage.getStageNo())
                .map(next -> {
                    stageProgressRepository.save(StageProgress.start(progress.getMember(), next, now));
                    return StageResponse.of(next);
                })
                .orElse(null);
    }

    private StageProgress lockCurrent(Long memberId) {
        return stageProgressRepository.findInProgressForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NO_ROOM_IN_PROGRESS));
    }

    /** 대본이 없으면 끝난 것으로 본다 */
    private boolean dialogueFinished(StageProgress progress) {
        DialogueScript script = DialogueScript.from(stageDialogueLineRepository.findByStage(progress.getStage().getId()));
        return script.isEmpty() || script.steps().get(script.clamp(progress.getDialogueStep())).isEnd();
    }

    private HintsResponse hints(StageProgress progress) {
        List<String> all = stageHintRepository.findTexts(progress.getStage().getId());
        int opened = Math.min(progress.getHintsOpened(), all.size());
        return new HintsResponse(all.size(), all.subList(0, opened));
    }

    /** 지금 구간에서 쓴 횟수. 열린 구간이 없으면 0 (다음 제출이 새 구간을 시작한다) */
    private int usedInWindow(StageProgress progress, LocalDateTime now) {
        if (!progress.isWindowOpen(now)) {
            return 0;
        }
        return (int) answerAttemptRepository.countByMemberIdAndStageIdAndCreatedAtGreaterThanEqual(
                progress.getMember().getId(), progress.getStage().getId(), progress.getWindowStartedAt());
    }

    private static AttemptStatusResponse attemptStatus(StageProgress progress, int used, LocalDateTime now) {
        int remaining = Math.max(0, StageProgress.MAX_ATTEMPTS - used);
        LocalDateTime resetAt = progress.isWindowOpen(now) ? progress.windowResetAt() : null;
        return new AttemptStatusResponse(StageProgress.MAX_ATTEMPTS, remaining, resetAt);
    }
}
