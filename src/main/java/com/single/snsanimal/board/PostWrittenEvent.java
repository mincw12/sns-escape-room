package com.single.snsanimal.board;

import java.time.LocalDateTime;

/** 글을 썼다 (전체 게시판 · 1부 채팅방 모두, BoardService.write) */
public record PostWrittenEvent(Long memberId, LocalDateTime writtenAt) {
}
