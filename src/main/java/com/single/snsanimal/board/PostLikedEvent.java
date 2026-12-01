package com.single.snsanimal.board;

import java.time.LocalDateTime;

/**
 * 글에 좋아요가 새로 눌렸다 (이미 눌러 둔 것을 다시 보낸 경우는 아님, BoardService.like).
 * @param authorId 좋아요를 받은 글쓴이 @param likerId 누른 사람
 */
public record PostLikedEvent(Long authorId, Long likerId, LocalDateTime likedAt) {
}
