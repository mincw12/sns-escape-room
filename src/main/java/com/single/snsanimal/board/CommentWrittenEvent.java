package com.single.snsanimal.board;

import java.time.LocalDateTime;

/** 댓글을 달았다 (CommentService.write) */
public record CommentWrittenEvent(Long memberId, LocalDateTime writtenAt) {
}
