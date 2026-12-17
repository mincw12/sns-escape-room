package com.single.snsanimal.mystery;

import com.single.snsanimal.mystery.dto.MysteryEndingCardResponse;
import com.single.snsanimal.mystery.dto.MysteryEndingsResponse;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** 엔딩 모음 계산 (DB 없이). 예시 사건: 진실 · 증거 부족 · 요리사 전용 누명 · 기본 누명 */
class EndingCollectionTest {

    static final LocalDateTime T = LocalDateTime.of(2026, 12, 18, 10, 0);

    private static <X> X id(X entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    private static final List<MysteryEnding> ENDINGS = List.of(
            id(MysteryEnding.of(1L, EndingKind.WRONGFUL, null, "누명", "엉뚱한 사람이 잡혔다."), 74L),
            id(MysteryEnding.of(1L, EndingKind.TRUE, null, "진실", "자백했다."), 71L),
            id(MysteryEnding.of(1L, EndingKind.INSUFFICIENT, null, "증거 부족", "떠났다."), 72L),
            id(MysteryEnding.of(1L, EndingKind.WRONGFUL, 302L, "요리사의 누명", "요리사가 잡혀갔다."), 73L));

    private static PlaySession finished(EndingKind kind, Long endingId, LocalDateTime at) {
        PlaySession s = PlaySession.start(1L, 7L);
        ReflectionTestUtils.setField(s, "status", SessionStatus.FINISHED);
        ReflectionTestUtils.setField(s, "endingKind", kind);
        ReflectionTestUtils.setField(s, "endingId", endingId);
        ReflectionTestUtils.setField(s, "finishedAt", at);
        return s;
    }

    private static PlaySession retried(EndingKind finalKind, Long finalEndingId, LocalDateTime firstAt, LocalDateTime at) {
        PlaySession s = finished(finalKind, finalEndingId, at);
        ReflectionTestUtils.setField(s, "firstEndingKind", EndingKind.INSUFFICIENT);
        ReflectionTestUtils.setField(s, "firstFinishedAt", firstAt);
        return s;
    }

    @Test
    void 아무것도_안_끝냈으면_종류만_보이고_제목은_없다() {
        MysteryEndingsResponse r = EndingCollection.build(ENDINGS, List.of()).get(1L);

        assertThat(r.getCollected()).isZero();
        assertThat(r.getTotal()).isEqualTo(4);
        // 진실 → 증거 부족 → 누명 (사람 전용 먼저) 순서, 제목은 숨김
        assertThat(r.getEndings()).extracting(MysteryEndingCardResponse::getId, MysteryEndingCardResponse::getKind,
                MysteryEndingCardResponse::getTitle).containsExactly(
                tuple(71L, EndingKind.TRUE, null), tuple(72L, EndingKind.INSUFFICIENT, null),
                tuple(73L, EndingKind.WRONGFUL, null), tuple(74L, EndingKind.WRONGFUL, null));
    }

    @Test
    void 끝낸_판의_엔딩과_재도전한_판의_첫_결과를_모은다() {
        Map<Long, MysteryEndingsResponse> all = EndingCollection.build(ENDINGS, List.of(
                finished(EndingKind.WRONGFUL, 74L, T),
                retried(EndingKind.TRUE, 71L, T.plusHours(1), T.plusHours(2))));

        MysteryEndingsResponse r = all.get(1L);
        assertThat(r.getCollected()).isEqualTo(3);
        assertThat(r.getEndings()).extracting(MysteryEndingCardResponse::getTitle, MysteryEndingCardResponse::getGot,
                MysteryEndingCardResponse::getRetryOnly, MysteryEndingCardResponse::getGotAt).containsExactly(
                tuple("진실", true, true, T.plusHours(2)),            // 재도전으로만
                tuple("증거 부족", true, false, T.plusHours(1)),       // 재도전 전 첫 결과
                tuple(null, false, false, null),                      // 요리사 전용 누명은 아직
                tuple("누명", true, false, T));
    }

    @Test
    void 같은_엔딩을_첫_시도로도_얻으면_재도전_표시가_빠지고_처음_얻은_때가_남는다() {
        MysteryEndingsResponse r = EndingCollection.build(ENDINGS, List.of(
                retried(EndingKind.TRUE, 71L, T, T.plusHours(1)),
                finished(EndingKind.TRUE, 71L, T.plusHours(5)))).get(1L);

        MysteryEndingCardResponse truth = r.getEndings().get(0);
        assertThat(truth.getRetryOnly()).isFalse();
        assertThat(truth.getGotAt()).isEqualTo(T.plusHours(1));
        assertThat(r.getCollected()).isEqualTo(2); // 진실 + 첫 결과 증거 부족 (여러 번 얻어도 한 번)
    }

    @Test
    void 엔딩_글이_없는_판은_세지_않는다() {
        MysteryEndingsResponse r = EndingCollection.build(ENDINGS, List.of(finished(EndingKind.TRUE, null, T))).get(1L);

        assertThat(r.getCollected()).isZero();
    }
}
