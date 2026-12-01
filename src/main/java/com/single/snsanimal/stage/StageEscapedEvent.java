package com.single.snsanimal.stage;

import java.time.LocalDateTime;

/**
 * 방을 탈출했다 (정답 제출이 맞았을 때, RoomService.submit). 업적 등 다른 기능이 받아서 쓴다.
 * 같은 트랜잭션 안에서 바로 처리된다 (@EventListener) — 탈출이 취소되면 그 결과도 같이 취소된다.
 * @param lastOfPart 그 부의 마지막 방이었는지 (다음 방이 없음)
 */
public record StageEscapedEvent(Long memberId, int partNo, int stageNo, boolean lastOfPart, LocalDateTime escapedAt) {
}
