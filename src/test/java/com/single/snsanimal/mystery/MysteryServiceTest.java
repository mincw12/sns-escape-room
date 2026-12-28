package com.single.snsanimal.mystery;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.mystery.dto.MysteryActionResponse;
import com.single.snsanimal.mystery.dto.MysterySessionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MysteryServiceTest {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 17, 21, 0);

    @Mock MysteryCaseRepository caseRepository;
    @Mock CaseContentLoader contentLoader;
    @Mock PlaySessionRepository sessionRepository;
    @Mock SessionEventRepository eventRepository;
    @Mock MemberRepository memberRepository;
    @Mock MysteryEndingRepository endingRepository;
    @Mock org.springframework.context.ApplicationEventPublisher events;
    MysteryService service;

    @org.mockito.Mock com.single.snsanimal.escape.ThemeAccess themeAccess;
    @org.mockito.Mock com.single.snsanimal.escape.PartProgress partProgress;
    @org.mockito.Mock MysteryImageRepository imageRepository;
    Member user;

    @BeforeEach
    void setUp() {
        service = new MysteryService(caseRepository, contentLoader, sessionRepository, eventRepository, memberRepository,
                new EndingCollection(sessionRepository, endingRepository),
                Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL), events, themeAccess, partProgress, imageRepository);
        org.mockito.Mockito.lenient().when(themeAccess.canSee(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(true);
        user = Member.signup("user1", "user1@test.com", "hash", "탐정");
    }

    private static <T> T id(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    private MysteryCase givenCase(boolean released) {
        MysteryCase c = id(MysteryCase.of(9L, "사라진 열쇠", "비 오는 밤.", "조수", "없어요.", released), 1L);
        given(caseRepository.findById(1L)).willReturn(Optional.of(c));
        return c;
    }

    /** 3단계 사건 (마지막 단계부터 다시) */
    private CaseContent threeStages(MysteryCase c) {
        List<MysteryStage> stages = List.of(id(MysteryStage.of(1L, 1, "언제", "?", false, 0, null), 10L),
                id(MysteryStage.of(1L, 2, "누구", "?", false, 0, null), 20L),
                id(MysteryStage.of(1L, 3, "범인", "?", false, 2, null), 30L));
        return new CaseContent(c, stages, List.of(id(MysteryOption.of(10L, 1, "아침", true), 101L),
                id(MysteryOption.of(30L, 1, "정원사", true), 301L)), List.of(),
                List.of(id(MysteryNpc.of(1L, 1, "정원사", null, "모르겠소."), 40L)), List.of(), List.of(), List.of(), List.of());
    }

    private CaseContent content(MysteryCase c) {
        MysteryStage s1 = id(MysteryStage.of(1L, 1, "범인", "범인은?", false, 0, null), 10L);
        return new CaseContent(c, List.of(s1), List.of(id(MysteryOption.of(10L, 1, "정원사", true), 101L)), List.of(),
                List.of(id(MysteryNpc.of(1L, 1, "정원사", null, "모르겠소."), 40L)),
                List.of(id(MysteryClue.found(1L, 1, "장갑", "흙 묻은 장갑", "정원", null, 1), 2L)),
                List.of(), List.of(), List.of());
    }

    @Test
    void 공개_전_사건은_일반_회원에게_없는_사건처럼_보인다() {
        givenCase(false);
        given(memberRepository.findById(7L)).willReturn(Optional.of(user));

        assertThatThrownBy(() -> service.start(7L, 1L, false)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MYSTERY_CASE_NOT_FOUND);
        verify(contentLoader, never()).load(any());
    }

    @Test
    void 공개_전_사건도_관리자는_시작한다() {
        MysteryCase c = givenCase(false);
        ReflectionTestUtils.setField(user, "role", MemberRole.ADMIN);
        given(memberRepository.findById(7L)).willReturn(Optional.of(user));
        given(contentLoader.load(c)).willReturn(content(c));
        given(sessionRepository.findFirstByMemberIdAndCaseIdAndStatusOrderByIdDesc(7L, 1L, SessionStatus.PLAYING))
                .willReturn(Optional.empty());
        given(sessionRepository.save(any(PlaySession.class))).willAnswer(inv -> id(inv.getArgument(0), 500L));

        MysterySessionResponse view = service.start(7L, 1L, false);

        assertThat(view.getSessionId()).isEqualTo(500L);
        assertThat(view.getStatus()).isEqualTo(SessionStatus.PLAYING);
    }

    @Test
    void 내용이_없는_사건은_시작할_수_없다() {
        MysteryCase c = givenCase(true);
        given(contentLoader.load(c)).willReturn(new CaseContent(c, List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of()));

        assertThatThrownBy(() -> service.start(7L, 1L, false)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MYSTERY_NOT_READY);
    }

    @Test
    void 진행_중인_판이_있으면_이어_하고_restart_면_버리고_새로_시작한다() {
        MysteryCase c = givenCase(true);
        given(contentLoader.load(c)).willReturn(content(c));
        PlaySession playing = id(PlaySession.start(1L, 7L), 400L);
        given(sessionRepository.findFirstByMemberIdAndCaseIdAndStatusOrderByIdDesc(7L, 1L, SessionStatus.PLAYING))
                .willReturn(Optional.of(playing));
        given(eventRepository.findBySessionIdOrderByIdAsc(400L)).willReturn(List.of());

        assertThat(service.start(7L, 1L, false).getSessionId()).isEqualTo(400L);
        verify(sessionRepository, never()).save(any());

        given(sessionRepository.save(any(PlaySession.class))).willAnswer(inv -> id(inv.getArgument(0), 401L));
        assertThat(service.start(7L, 1L, true).getSessionId()).isEqualTo(401L);
        assertThat(playing.getStatus()).isEqualTo(SessionStatus.ABANDONED);
    }

    @Test
    void 증거_부족으로_끝난_판은_다시_열어도_그_판이라_재도전할_수_있고_다른_엔딩은_새_판() {
        MysteryCase c = givenCase(true);
        given(contentLoader.load(c)).willReturn(content(c));
        PlaySession insufficient = id(PlaySession.start(1L, 7L), 400L);
        ReflectionTestUtils.setField(insufficient, "status", SessionStatus.FINISHED);
        ReflectionTestUtils.setField(insufficient, "endingKind", EndingKind.INSUFFICIENT);
        given(sessionRepository.findFirstByMemberIdAndCaseIdOrderByIdDesc(7L, 1L)).willReturn(Optional.of(insufficient));
        given(eventRepository.findBySessionIdOrderByIdAsc(400L)).willReturn(List.of());

        MysterySessionResponse reopened = service.start(7L, 1L, false);

        assertThat(reopened.getSessionId()).isEqualTo(400L);
        assertThat(reopened.getEnding().getCanRetry()).isTrue();
        verify(sessionRepository, never()).save(any());

        // 진실 엔딩이면 다시 열 때 새 판
        ReflectionTestUtils.setField(insufficient, "endingKind", EndingKind.TRUE);
        given(sessionRepository.save(any(PlaySession.class))).willAnswer(inv -> id(inv.getArgument(0), 401L));
        assertThat(service.start(7L, 1L, false).getSessionId()).isEqualTo(401L);
    }

    @Test
    void 마지막_지목으로_판이_끝나면_업적_쪽에_알리고_중간_단계_추리는_알리지_않는다() {
        // 한 단계짜리 사건: 첫 추리가 곧 마지막 지목
        MysteryCase c = givenCase(true);
        given(contentLoader.load(c)).willReturn(content(c));
        PlaySession session = id(PlaySession.start(1L, 7L), 400L);
        given(sessionRepository.findByIdAndMemberId(400L, 7L)).willReturn(Optional.of(session));
        given(eventRepository.findBySessionIdOrderByIdAsc(400L)).willReturn(List.of());
        given(eventRepository.save(any(SessionEvent.class))).willAnswer(inv -> id(inv.getArgument(0), 900L));

        service.deduce(7L, 400L, List.of(101L), null, null);

        verify(events).publishEvent(new MysteryFinishedEvent(7L, 1L, NOW));

        // 세 단계짜리 사건의 1단계 추리는 판을 끝내지 않는다
        org.mockito.Mockito.reset(events);
        MysteryCase c3 = givenCase(true);
        given(contentLoader.load(c3)).willReturn(threeStages(c3));
        PlaySession s3 = id(PlaySession.start(1L, 7L), 500L);
        given(sessionRepository.findByIdAndMemberId(500L, 7L)).willReturn(Optional.of(s3));
        given(eventRepository.findBySessionIdOrderByIdAsc(500L)).willReturn(List.of());
        service.deduce(7L, 500L, List.of(101L), null, null);
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void 진실을_못_봤으면_마지막_단계부터_다시는_막힌다() {
        MysteryCase c = givenCase(true);
        given(contentLoader.load(c)).willReturn(content(c));

        assertThatThrownBy(() -> service.startAtFinal(7L, 1L)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MYSTERY_FINAL_START_LOCKED);
    }

    @Test
    void 진실을_본_판의_수사_기록을_옮겨_마지막_단계에서_새로_시작하고_마지막_지목은_빼다() {
        MysteryCase c = givenCase(true);
        given(contentLoader.load(c)).willReturn(threeStages(c));
        PlaySession truth = id(PlaySession.start(1L, 7L), 400L);
        ReflectionTestUtils.setField(truth, "status", SessionStatus.FINISHED);
        ReflectionTestUtils.setField(truth, "endingKind", EndingKind.TRUE);
        PlaySession playing = id(PlaySession.start(1L, 7L), 401L);
        given(sessionRepository.findFirstByMemberIdAndCaseIdAndStatusAndEndingKindOrderByIdDesc(7L, 1L,
                SessionStatus.FINISHED, EndingKind.TRUE)).willReturn(Optional.of(truth));
        given(sessionRepository.findFirstByMemberIdAndCaseIdAndStatusOrderByIdDesc(7L, 1L, SessionStatus.PLAYING))
                .willReturn(Optional.of(playing));
        given(sessionRepository.save(any(PlaySession.class))).willAnswer(inv -> id(inv.getArgument(0), 402L));
        // 진실을 본 판: 질문 → 수첩에 적기 → 1단계 추리 → 마지막 지목
        SessionEvent ask = id(SessionEvent.question(400L, 1, 40L, 50L, 60L), 900L);
        SessionEvent note = id(SessionEvent.note(400L, 1, 900L, 5L), 901L);
        SessionEvent stage1 = id(SessionEvent.deduction(400L, 1, "o:101|c:|n:", true), 902L);
        SessionEvent last = id(SessionEvent.deduction(400L, 3, "o:301|c:3|n:901", true), 903L);
        given(eventRepository.findBySessionIdOrderByIdAsc(400L)).willReturn(List.of(ask, note, stage1, last));
        long[] next = {1000};
        given(eventRepository.save(any(SessionEvent.class))).willAnswer(inv -> id(inv.getArgument(0), next[0]++));

        MysterySessionResponse view = service.startAtFinal(7L, 1L);

        assertThat(playing.getStatus()).isEqualTo(SessionStatus.ABANDONED); // 진행 중이던 판은 버림
        assertThat(view.getSessionId()).isEqualTo(402L);
        assertThat(view.getCurrentStage()).isEqualTo(3);
        assertThat(view.getStartStage()).isEqualTo(3);
        assertThat(view.getStatus()).isEqualTo(SessionStatus.PLAYING);
        assertThat(view.getElapsedMs()).isZero();
        var saved = org.mockito.ArgumentCaptor.forClass(SessionEvent.class);
        verify(eventRepository, org.mockito.Mockito.times(3)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(SessionEvent::getKind)
                .containsExactly(EventKind.QUESTION, EventKind.NOTE, EventKind.DEDUCTION); // 마지막 지목은 빠짐
        assertThat(saved.getAllValues()).allSatisfy(e -> assertThat(e.getSessionId()).isEqualTo(402L));
        assertThat(saved.getAllValues().get(1).getRefEventId()).isEqualTo(1000L); // 수첩이 옮긴 질문을 가리킴
        assertThat(saved.getAllValues().get(1).getGainedClueId()).isEqualTo(5L);
        assertThat(view.getNotes()).hasSize(1);
    }

    @Test
    void 엔딩_모음은_시작할_수_있는_사람만_본다() {
        givenCase(false);
        given(memberRepository.findById(7L)).willReturn(Optional.of(user)); // 일반 회원, 공개 전

        assertThatThrownBy(() -> service.endings(7L, 1L)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MYSTERY_CASE_NOT_FOUND);
    }

    @Test
    void 엔딩_모음은_내_끝낸_판으로_센다() {
        givenCase(true);
        PlaySession done = id(PlaySession.start(1L, 7L), 400L);
        ReflectionTestUtils.setField(done, "status", SessionStatus.FINISHED);
        ReflectionTestUtils.setField(done, "endingKind", EndingKind.TRUE);
        ReflectionTestUtils.setField(done, "endingId", 70L);
        given(endingRepository.findByCaseIdIn(List.of(1L))).willReturn(List.of(
                id(MysteryEnding.of(1L, EndingKind.TRUE, null, "진실", "글"), 70L),
                id(MysteryEnding.of(1L, EndingKind.WRONGFUL, null, "누명", "글"), 71L)));
        given(sessionRepository.findByMemberIdAndCaseIdInAndStatus(7L, List.of(1L), SessionStatus.FINISHED))
                .willReturn(List.of(done));

        var r = service.endings(7L, 1L);

        assertThat(r.getCollected()).isEqualTo(1);
        assertThat(r.getTotal()).isEqualTo(2);
    }

    @Test
    void 재도전하면_진행_중으로_돌아가고_두_번은_안_된다() {
        MysteryCase c = givenCase(true);
        given(contentLoader.load(c)).willReturn(content(c));
        PlaySession session = id(PlaySession.start(1L, 7L), 400L);
        ReflectionTestUtils.setField(session, "status", SessionStatus.FINISHED);
        ReflectionTestUtils.setField(session, "endingKind", EndingKind.INSUFFICIENT);
        given(sessionRepository.findByIdAndMemberId(400L, 7L)).willReturn(Optional.of(session));
        given(eventRepository.findBySessionIdOrderByIdAsc(400L)).willReturn(List.of());

        assertThat(service.retry(7L, 400L).getSession().getStatus()).isEqualTo(SessionStatus.PLAYING);
        assertThatThrownBy(() -> service.retry(7L, 400L)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MYSTERY_RETRY_NOT_AVAILABLE);
    }

    @Test
    void 행동은_저장하고_기록_한_줄과_바뀐_판을_돌려준다() {
        MysteryCase c = givenCase(true);
        given(contentLoader.load(c)).willReturn(content(c));
        PlaySession session = id(PlaySession.start(1L, 7L), 400L);
        given(sessionRepository.findByIdAndMemberId(400L, 7L)).willReturn(Optional.of(session));
        given(eventRepository.findBySessionIdOrderByIdAsc(400L)).willReturn(List.of());
        given(eventRepository.save(any(SessionEvent.class))).willAnswer(inv -> id(inv.getArgument(0), 900L));

        MysteryActionResponse res = service.report(7L, 400L, "정원");

        assertThat(res.getEntry().getId()).isEqualTo(900L);
        assertThat(res.getEntry().getLine()).isEqualTo("장갑");
        assertThat(res.getSession().getClues()).extracting("name").containsExactly("장갑");
    }

    @Test
    void 다른_회원의_판은_없는_판처럼_보인다() {
        given(sessionRepository.findByIdAndMemberId(400L, 8L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.session(8L, 400L)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MYSTERY_SESSION_NOT_FOUND);
        assertThatThrownBy(() -> service.recordElapsed(8L, 400L, 1000)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MYSTERY_SESSION_NOT_FOUND);
    }
}
