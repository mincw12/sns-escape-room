package com.single.snsanimal.mystery;

import java.time.LocalDateTime;

/** 머더 미스터리 한 판을 마지막 지목으로 끝냈다 (재도전 · 마지막 단계부터 다시 포함, MysteryService.deduce). 업적 쪽이 받는다 */
public record MysteryFinishedEvent(Long memberId, Long caseId, LocalDateTime finishedAt) {
}
