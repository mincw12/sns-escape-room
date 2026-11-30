package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.dto.AnswerResultResponse;
import com.single.snsanimal.stage.dto.AttemptStatusResponse;
import com.single.snsanimal.stage.dto.HintsResponse;
import com.single.snsanimal.stage.dto.RoomImageResponse;
import com.single.snsanimal.stage.dto.RoomResponse;
import com.single.snsanimal.stage.dto.StageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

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

    private final StageProgressRepository stageProgressRepository;
    private final StageRepository stageRepository;
    private final StageAnswerRepository stageAnswerRepository;
    private final AnswerAttemptRepository answerAttemptRepository;
    private final StageHintRepository stageHintRepository;
    private final StageDialogueLineRepository stageDialogueLineRepository;
    private final StageImageRepository stageImageRepository;
    private final InventoryService inventoryService;
    private final Clock clock;

    /** 지금 진행 중인 방, 문제, 뮤즈의 말, 남은 시도, 연 힌트. 모든 방을 탈출했으면 빈 응답 */
    public RoomResponse currentRoom(Long memberId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return stageProgressRepository.findInProgressWithStage(memberId)
                .map(progress -> {
                    Stage stage = progress.getStage();
                    return new RoomResponse(
                            StageResponse.of(stage),
                            stage.getPuzzle(),
                            stage.getQuestion(),
                            stage.getMuseIntro(),
                            attemptStatus(progress, usedInWindow(progress, now), now),
                            hints(progress),
                            stageDialogueLineRepository.existsByStageId(stage.getId()),
                            images(stage.getId()));
                })
                .orElseGet(RoomResponse::allCleared);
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
        String normalized = AnswerNormalizer.normalize(submitted);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT); // 공백뿐인 입력은 횟수를 깎지 않는다
        }

        StageProgress progress = lockCurrent(memberId);
        Stage stage = progress.getStage();

        List<String> answers = stageAnswerRepository.findAcceptedAnswers(stage.getId()); // 필터 전용 단어는 정답이 아니다
        if (answers.isEmpty()) {
            throw new BusinessException(ErrorCode.ANSWER_NOT_READY);
        }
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
        boolean correct = answers.contains(normalized);
        answerAttemptRepository.save(AnswerAttempt.of(progress.getMember(), stage, submitted, correct));

        if (!correct) {
            return new AnswerResultResponse(false, attemptStatus(progress, used + 1, now), null, null, null);
        }
        StageResponse next = escape(progress, stage, now);
        // 보상은 따로 저장하지 않는다: 탈출 기록이 곧 보관함이다. 화면 알림(토스트)용으로 무엇을 받았는지만 알려 준다
        return new AnswerResultResponse(true, null, stage.getMuseSolved(), next, inventoryService.rewardOf(stage));
    }

    /** 힌트를 하나 더 연다 (앞에서부터). 연 힌트 전부를 돌려준다 */
    @Transactional
    public HintsResponse openHint(Long memberId) {
        StageProgress progress = lockCurrent(memberId);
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
    public StageImageRepository.Content image(Long memberId, int seq) {
        StageProgress progress = stageProgressRepository.findInProgressWithStage(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NO_ROOM_IN_PROGRESS));
        return stageImageRepository.findContent(progress.getStage().getId(), seq)
                .orElseThrow(() -> new BusinessException(ErrorCode.IMAGE_NOT_FOUND));
    }

    private List<RoomImageResponse> images(Long stageId) {
        return stageImageRepository.findInfos(stageId).stream()
                .map(i -> new RoomImageResponse(i.getSeq(), i.getAltText(), IMAGE_URL + i.getSeq()))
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
