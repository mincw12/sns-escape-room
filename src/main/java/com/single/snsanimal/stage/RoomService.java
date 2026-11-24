package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.dto.AnswerResultResponse;
import com.single.snsanimal.stage.dto.AttemptStatusResponse;
import com.single.snsanimal.stage.dto.RoomResponse;
import com.single.snsanimal.stage.dto.StageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 방탈출: 지금 있는 방 조회 + 정답 제출 (PLAN.md 5-2, 5-3).
 * 정답 값은 어떤 응답에도 담지 않는다. 맞혔는지와 남은 횟수만 알려준다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoomService {

    private final StageProgressRepository stageProgressRepository;
    private final StageRepository stageRepository;
    private final StageAnswerRepository stageAnswerRepository;
    private final AnswerAttemptRepository answerAttemptRepository;
    private final Clock clock;

    /** 지금 진행 중인 방, 퍼즐, 남은 시도 횟수. 모든 방을 탈출했으면 빈 응답 */
    public RoomResponse currentRoom(Long memberId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return stageProgressRepository.findInProgressWithStage(memberId)
                .map(progress -> new RoomResponse(
                        StageResponse.of(progress.getStage()),
                        progress.getStage().getPuzzle(),
                        attemptStatus(progress, usedInWindow(progress, now), now)))
                .orElseGet(() -> new RoomResponse(null, null, null));
    }

    /**
     * 정답 제출.
     * 1. 진행 중인 방을 잠근다 (동시 제출로 10번을 넘기지 않게)
     * 2. 정답이 아직 등록되지 않은 방이거나 횟수를 다 썼으면 기록 없이 거절한다
     * 3. 열린 구간이 없으면 지금부터 1시간 구간을 시작하고, 제출을 기록한다
     * 4. 맞혔으면 지금 방을 탈출하고 다음 방에 들어간다
     */
    @Transactional
    public AnswerResultResponse submit(Long memberId, String submitted) {
        String normalized = AnswerNormalizer.normalize(submitted);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT); // 공백뿐인 입력은 횟수를 깎지 않는다
        }

        StageProgress progress = stageProgressRepository.findInProgressForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NO_ROOM_IN_PROGRESS));
        Stage stage = progress.getStage();

        List<String> answers = stageAnswerRepository.findAnswersByStageId(stage.getId());
        if (answers.isEmpty()) {
            throw new BusinessException(ErrorCode.ANSWER_NOT_READY);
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
            return new AnswerResultResponse(false, attemptStatus(progress, used + 1, now), null);
        }
        return new AnswerResultResponse(true, null, escape(progress, stage, now));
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
