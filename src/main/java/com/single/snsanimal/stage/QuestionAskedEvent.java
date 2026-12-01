package com.single.snsanimal.stage;

import java.time.LocalDateTime;

/** 바다거북 스프에서 질문을 했다 (판정을 받아 기록된 질문만, TurtleSoupService.ask) */
public record QuestionAskedEvent(Long memberId, LocalDateTime askedAt) {
}
