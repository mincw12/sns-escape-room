package com.single.snsanimal.mystery;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.mystery.dto.MysteryActionResponse;
import com.single.snsanimal.mystery.dto.MysteryEndingsResponse;
import com.single.snsanimal.mystery.dto.MysterySessionResponse;
import com.single.snsanimal.stage.RoomGate;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 머더 미스터리 플레이 (PLAN.md 6-5). 규칙은 MysteryPlay 에 있고, 여기서는 읽고 · 권한을 보고 · 저장한다.
 * 서버는 행동할 때마다 그 행동의 결과만 더해 돌려준다 — 아직 얻지 않은 단서 · 대사 · 정답은 내려보내지 않는다.
 * 공개 전(released = false) 사건은 관리자와 테스트 계정만 (없는 사건처럼 MYSTERY_001).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class MysteryService {

    private final MysteryCaseRepository caseRepository;
    private final CaseContentLoader contentLoader;
    private final PlaySessionRepository sessionRepository;
    private final SessionEventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final EndingCollection endingCollection;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final com.single.snsanimal.escape.ThemeAccess themeAccess;
    private final com.single.snsanimal.escape.PartProgress partProgress;
    private final MysteryImageRepository imageRepository;

    /**
     * 이어 하기: 진행 중인 판이 있으면 그 판. 없어도 마지막 판이 증거 부족이라 재도전할 수 있으면 그 판 (엔딩 화면 그대로 —
     * 새로고침해도 재도전 기회를 잃지 않게). 그 밖에는 새 판. restart 면 진행 중인 판을 버리고 새로
     */
    public MysterySessionResponse start(Long memberId, Long caseId, boolean restart) {
        MysteryCase mysteryCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_CASE_NOT_FOUND));
        assertCanPlay(memberId, mysteryCase);
        CaseContent content = contentLoader.load(mysteryCase);
        if (!content.isReady()) {
            throw new BusinessException(ErrorCode.MYSTERY_NOT_READY);
        }
        PlaySession playing = sessionRepository
                .findFirstByMemberIdAndCaseIdAndStatusOrderByIdDesc(memberId, caseId, SessionStatus.PLAYING)
                .orElse(null);
        if (playing != null && !restart) {
            return new MysteryPlay(content, playing, eventRepository.findBySessionIdOrderByIdAsc(playing.getId()), seoulNow().toLocalDate()).view();
        }
        if (playing == null && !restart) {
            PlaySession retryable = sessionRepository.findFirstByMemberIdAndCaseIdOrderByIdDesc(memberId, caseId)
                    .filter(PlaySession::canRetry).orElse(null);
            if (retryable != null) {
                return new MysteryPlay(content, retryable, eventRepository.findBySessionIdOrderByIdAsc(retryable.getId()), seoulNow().toLocalDate()).view();
            }
            // 1대1 대화 방식(V28)은 엔딩 뒤에도 그 판으로 돌아온다 (엔딩 · 히든 문제를 이어서). 새로 하려면 restart
            PlaySession finished = mysteryCase.isChatMode()
                    ? sessionRepository.findFirstByMemberIdAndCaseIdOrderByIdDesc(memberId, caseId)
                            .filter(p -> p.getStatus() == SessionStatus.FINISHED).orElse(null)
                    : null;
            if (finished != null) {
                return new MysteryPlay(content, finished, eventRepository.findBySessionIdOrderByIdAsc(finished.getId()), seoulNow().toLocalDate()).view();
            }
        }
        if (playing != null) {
            playing.abandon();
        }
        PlaySession session = sessionRepository.save(PlaySession.start(caseId, memberId));
        return new MysteryPlay(content, session, List.of(), seoulNow().toLocalDate()).view();
    }

    /**
     * 진실 엔딩을 본 회원의 '마지막 단계부터 다시' (엔딩 수집용). 진실을 본 마지막 판의 수사 기록을 새 판으로 옮기고
     * (마지막 지목만 빼고) 마지막 단계에서 시작한다. 진행 중인 판이 있으면 버린다. 걸린 시간은 0부터.
     * 진실을 아직 못 봤으면 MYSTERY_009 (누명 뒤 바로 다른 사람을 찍어 보는 지름길이 되지 않게)
     */
    public MysterySessionResponse startAtFinal(Long memberId, Long caseId) {
        MysteryCase mysteryCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_CASE_NOT_FOUND));
        assertCanPlay(memberId, mysteryCase);
        CaseContent content = contentLoader.load(mysteryCase);
        if (!content.isReady()) {
            throw new BusinessException(ErrorCode.MYSTERY_NOT_READY);
        }
        PlaySession truth = sessionRepository.findFirstByMemberIdAndCaseIdAndStatusAndEndingKindOrderByIdDesc(
                        memberId, caseId, SessionStatus.FINISHED, EndingKind.TRUE)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_FINAL_START_LOCKED));
        sessionRepository.findFirstByMemberIdAndCaseIdAndStatusOrderByIdDesc(memberId, caseId, SessionStatus.PLAYING)
                .ifPresent(PlaySession::abandon);

        int last = content.lastStageNo();
        PlaySession session = sessionRepository.save(PlaySession.startAt(caseId, memberId, last));
        Map<Long, Long> newIds = new HashMap<>();
        List<SessionEvent> copied = new ArrayList<>();
        for (SessionEvent e : eventRepository.findBySessionIdOrderByIdAsc(truth.getId())) {
            if (e.getKind() == EventKind.DEDUCTION && e.getStageNo() >= last) {
                continue; // 마지막 지목은 옮기지 않는다
            }
            Long ref = e.getRefEventId() == null ? null : newIds.get(e.getRefEventId());
            SessionEvent saved = eventRepository.save(e.copyTo(session.getId(), ref));
            newIds.put(e.getId(), saved.getId());
            copied.add(saved);
        }
        return new MysteryPlay(content, session, copied, seoulNow().toLocalDate()).view();
    }

    @Transactional(readOnly = true)
    public MysterySessionResponse session(Long memberId, Long sessionId) {
        return load(memberId, sessionId).view();
    }

    public MysteryActionResponse report(Long memberId, Long sessionId, String location) {
        return act(memberId, sessionId, play -> play.report(location));
    }

    public MysteryActionResponse ask(Long memberId, Long sessionId, Long npcId, Long questionId) {
        return act(memberId, sessionId, play -> play.ask(npcId, questionId));
    }

    public MysteryActionResponse show(Long memberId, Long sessionId, Long npcId, Long clueId, Long noteId) {
        return act(memberId, sessionId, play -> play.show(npcId, clueId, noteId));
    }

    public MysteryActionResponse note(Long memberId, Long sessionId, Long eventId) {
        return act(memberId, sessionId, play -> play.note(eventId));
    }

    public MysteryActionResponse deduce(Long memberId, Long sessionId, List<Long> optionIds, List<Long> clueIds,
                                        List<Long> noteIds) {
        return deduce(memberId, sessionId, optionIds, clueIds, noteIds, null);
    }

    /** notePairs: 같은 인물의 적은 말 두 개를 묶은 '모순' (증거 한 칸) */
    public MysteryActionResponse deduce(Long memberId, Long sessionId, List<Long> optionIds, List<Long> clueIds,
                                        List<Long> noteIds, List<List<Long>> notePairs) {
        LocalDateTime now = LocalDateTime.now(clock);
        MysteryActionResponse res = act(memberId, sessionId, play -> play.deduce(optionIds, clueIds, noteIds, notePairs, now));
        if (res.getSession().getStatus() == SessionStatus.FINISHED) {
            // 업적(모든 결말)은 업적 쪽이 판단한다. 같은 트랜잭션이라 지목이 취소되면 업적도 취소된다
            events.publishEvent(new MysteryFinishedEvent(memberId, res.getSession().getCaseId(), now));
        }
        return res;
    }

    /** 맞대 보기 (V28): 수첩의 단서 두 개 */
    public MysteryActionResponse compare(Long memberId, Long sessionId, Long clueA, Long clueB) {
        return act(memberId, sessionId, play -> play.compare(clueA, clueB));
    }

    /** 의심 메모 (V28): npcId = null 이면 건너뜀 */
    public MysteryActionResponse memo(Long memberId, Long sessionId, Long npcId) {
        return act(memberId, sessionId, play -> play.memo(npcId));
    }

    /** 칸 나눈 최종 지목 (V28). 하루 횟수는 서울 날짜로 센다 */
    public MysteryActionResponse accuse(Long memberId, Long sessionId, List<MysteryPlay.SlotAnswer> slots) {
        LocalDateTime now = seoulNow();
        MysteryActionResponse res = act(memberId, sessionId, play -> play.accuse(slots, now));
        if (res.getSession().getStatus() == SessionStatus.FINISHED) {
            events.publishEvent(new MysteryFinishedEvent(memberId, res.getSession().getCaseId(), now));
        }
        return res;
    }

    /** 히든 문제 열기 (V28). 이미 열었으면 그대로 */
    public MysteryActionResponse openHidden(Long memberId, Long sessionId) {
        MysteryPlay play = load(memberId, sessionId);
        if (play.hiddenOpened()) {
            return new MysteryActionResponse(null, play.view());
        }
        SessionEvent saved = eventRepository.save(play.openHidden());
        play.append(saved);
        return new MysteryActionResponse(play.entry(saved), play.view());
    }

    /** 히든 문제의 답 (V28) */
    public MysteryActionResponse solveHidden(Long memberId, Long sessionId, String answer) {
        return act(memberId, sessionId, play -> play.solveHidden(answer));
    }

    /** 사건 그림 하나 (V30): 이 판에서 지금 볼 수 있는 그림만. 아니면 MYSTERY_005 (있는지도 알리지 않는다) */
    @Transactional(readOnly = true)
    public MysteryImage image(Long memberId, Long sessionId, Long imageId) {
        MysteryPlay play = load(memberId, sessionId);
        boolean visible = play.visibleImages().stream().anyMatch(i -> i.id().equals(imageId));
        PlaySession session = sessionRepository.findByIdAndMemberId(sessionId, memberId).orElseThrow();
        return (visible ? imageRepository.findByIdAndCaseId(imageId, session.getCaseId()) : java.util.Optional.<MysteryImage>empty())
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
    }

    /** 사건 표지 (V32, reveal COVER): 그 사건을 시작할 수 있는 사람만. 없으면 MYSTERY_005 */
    @Transactional(readOnly = true)
    public MysteryImage cover(Long memberId, Long caseId) {
        MysteryCase mysteryCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_CASE_NOT_FOUND));
        assertCanPlay(memberId, mysteryCase);
        return imageRepository.findMetaByCaseId(caseId).stream().filter(m -> m.reveal() == ImageReveal.COVER).findFirst()
                .flatMap(m -> imageRepository.findByIdAndCaseId(m.id(), caseId))
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
    }

    private LocalDateTime seoulNow() {
        return LocalDateTime.ofInstant(clock.instant(), SEOUL);
    }

    private static final java.time.ZoneId SEOUL = java.time.ZoneId.of("Asia/Seoul");

    /** 증거 부족 엔딩 뒤 마지막 추리 재도전 (한 판에 한 번, 첫 결과는 판에 남는다). 안 되면 MYSTERY_008 */
    public MysteryActionResponse retry(Long memberId, Long sessionId) {
        MysteryPlay play = load(memberId, sessionId);
        play.retry();
        return new MysteryActionResponse(null, play.view());
    }

    /** 이 사건에서 본 엔딩 모음 (못 본 엔딩은 종류만). 공개 전 사건은 시작할 수 있는 사람만 */
    @Transactional(readOnly = true)
    public MysteryEndingsResponse endings(Long memberId, Long caseId) {
        MysteryCase mysteryCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_CASE_NOT_FOUND));
        assertCanPlay(memberId, mysteryCase);
        return endingCollection.of(memberId, caseId);
    }

    /** 화면이 잰 걸린 시간 (끝난 판은 그대로) */
    public void recordElapsed(Long memberId, Long sessionId, long elapsedMs) {
        PlaySession session = sessionRepository.findByIdAndMemberId(sessionId, memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_SESSION_NOT_FOUND));
        if (session.isPlaying()) {
            session.recordElapsed(elapsedMs, LocalDateTime.now(clock));
        }
    }

    private MysteryActionResponse act(Long memberId, Long sessionId, Function<MysteryPlay, SessionEvent> action) {
        MysteryPlay play = load(memberId, sessionId);
        SessionEvent saved = eventRepository.save(action.apply(play));
        play.append(saved);
        return new MysteryActionResponse(play.entry(saved), play.view());
    }

    private MysteryPlay load(Long memberId, Long sessionId) {
        PlaySession session = sessionRepository.findByIdAndMemberId(sessionId, memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_SESSION_NOT_FOUND));
        MysteryCase mysteryCase = caseRepository.findById(session.getCaseId())
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_CASE_NOT_FOUND));
        assertCanPlay(memberId, mysteryCase);
        return new MysteryPlay(contentLoader.load(mysteryCase), session,
                eventRepository.findBySessionIdOrderByIdAsc(session.getId()), seoulNow().toLocalDate());
    }

    /**
     * 공개된 사건 + 보이는 테마. 방탈출 테마의 부에 붙은 사건(V29)은 부가 공개됐고 앞 부를 깼어야 한다.
     * 아니면 관리자 · 테스트 계정만 (없는 사건처럼 MYSTERY_001)
     */
    private void assertCanPlay(Long memberId, MysteryCase mysteryCase) {
        if (mysteryCase.isReleased() && themeAccess.canSee(memberId, mysteryCase.getThemeId())
                && (!mysteryCase.isPartCase() || partProgress.canEnter(memberId, mysteryCase))) {
            return;
        }
        Member member = memberRepository.findById(memberId).orElse(null);
        if (member == null || !RoomGate.canTest(member)) {
            throw new BusinessException(ErrorCode.MYSTERY_CASE_NOT_FOUND);
        }
    }
}
