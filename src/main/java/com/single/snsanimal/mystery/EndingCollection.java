package com.single.snsanimal.mystery;

import com.single.snsanimal.mystery.dto.MysteryEndingCardResponse;
import com.single.snsanimal.mystery.dto.MysteryEndingsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 엔딩 모음 (리뷰 P3-01). 회원이 사건마다 본 엔딩 = 끝낸 판의 엔딩 + 재도전한 판의 첫 결과(V19 first_ending_kind).
 * 버린 판은 엔딩이 없고, 관리자 체험은 그림자 계정이라 섞이지 않는다. 어떻게 얻었든 모음에서는 같게 치고,
 * 재도전으로만 얻은 엔딩에만 retryOnly 를 붙인다. 못 본 엔딩은 종류만 (제목은 답의 실마리라 보내지 않는다).
 * 방탈출 목록(사건 여럿, 개수만)과 플레이 화면(사건 하나, 카드)이 같이 쓴다. 쿼리는 사건 수와 상관없이 2번
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EndingCollection {

    private final PlaySessionRepository sessionRepository;
    private final MysteryEndingRepository endingRepository;

    /** 사건 하나의 카드 */
    public MysteryEndingsResponse of(Long memberId, Long caseId) {
        return cards(memberId, List.of(caseId)).getOrDefault(caseId, new MysteryEndingsResponse(caseId, 0, 0, List.of()));
    }

    /** 사건마다 카드 (엔딩이 하나도 없는 사건은 빠진다) */
    public Map<Long, MysteryEndingsResponse> cards(Long memberId, Collection<Long> caseIds) {
        if (caseIds.isEmpty()) {
            return Map.of();
        }
        return build(endingRepository.findByCaseIdIn(caseIds),
                sessionRepository.findByMemberIdAndCaseIdInAndStatus(memberId, caseIds, SessionStatus.FINISHED));
    }

    /** 얻은 때 · 재도전으로만 얻었는지 */
    private record Got(LocalDateTime at, boolean retryOnly) {
        Got merge(LocalDateTime otherAt, boolean otherRetry) {
            LocalDateTime first = at == null ? otherAt : otherAt == null ? at : (otherAt.isBefore(at) ? otherAt : at);
            return new Got(first, retryOnly && otherRetry);
        }
    }

    /** DB 없이: 엔딩 행 + 끝낸 판 → 사건마다 카드 */
    static Map<Long, MysteryEndingsResponse> build(List<MysteryEnding> endings, List<PlaySession> finished) {
        Map<Long, List<MysteryEnding>> byCase = endings.stream()
                .collect(Collectors.groupingBy(MysteryEnding::getCaseId));
        Map<Long, Got> got = new HashMap<>();
        for (PlaySession s : finished) {
            if (s.getEndingId() != null) {
                got.merge(s.getEndingId(), new Got(s.getFinishedAt(), s.isRetried()),
                        (a, b) -> a.merge(b.at(), b.retryOnly()));
            }
            if (s.isRetried()) { // 재도전 전의 첫 결과 (종류만 남아 있어 그 종류의 기본 엔딩으로 본다)
                firstEnding(byCase.getOrDefault(s.getCaseId(), List.of()), s.getFirstEndingKind())
                        .ifPresent(e -> got.merge(e.getId(), new Got(s.getFirstFinishedAt(), false),
                                (a, b) -> a.merge(b.at(), b.retryOnly())));
            }
        }
        Map<Long, MysteryEndingsResponse> result = new HashMap<>();
        byCase.forEach((caseId, rows) -> {
            List<MysteryEndingCardResponse> cards = new ArrayList<>();
            rows.stream()
                    .filter(e -> e.getKind() != EndingKind.HIDDEN) // 히든 엔딩(V28)은 판의 엔딩이 아니라 모음에 넣지 않는다
                    .sorted(Comparator.comparing(MysteryEnding::getKind)
                            .thenComparing(e -> e.getOptionId() == null) // 사람 전용 엔딩 먼저
                            .thenComparing(MysteryEnding::getId))
                    .forEach(e -> {
                        Got g = got.get(e.getId());
                        cards.add(new MysteryEndingCardResponse(e.getId(), e.getKind(), g == null ? null : e.getTitle(),
                                g != null, g == null ? null : g.at(), g != null && g.retryOnly()));
                    });
            int collected = (int) cards.stream().filter(MysteryEndingCardResponse::getGot).count();
            result.put(caseId, new MysteryEndingsResponse(caseId, collected, cards.size(), cards));
        });
        return result;
    }

    /** 그 종류의 엔딩: 하나뿐이면 그것, 여럿이면 사람 전용이 아닌 기본 엔딩 */
    private static Optional<MysteryEnding> firstEnding(List<MysteryEnding> rows, EndingKind kind) {
        List<MysteryEnding> ofKind = rows.stream().filter(e -> e.getKind() == kind).toList();
        if (ofKind.size() == 1) {
            return Optional.of(ofKind.get(0));
        }
        return ofKind.stream().filter(e -> e.getOptionId() == null).findFirst();
    }
}
