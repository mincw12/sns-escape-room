package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.BoardResponse;
import com.single.snsanimal.board.dto.CommentPageResponse;
import com.single.snsanimal.board.dto.CommentRequest;
import com.single.snsanimal.board.dto.CommentResponse;
import com.single.snsanimal.board.dto.FeedResponse;
import com.single.snsanimal.board.dto.LikeResponse;
import com.single.snsanimal.board.dto.PostRequest;
import com.single.snsanimal.board.dto.PostResponse;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 게시판 (전체 게시판 + 방 게시판). 모두 ACTIVE 회원만 (SecurityConfig: /api/** 기본 규칙),
 * 방 게시판은 지금 그 방을 진행 중인 회원만 (BoardAccessPolicy). 작성자가 탈출한 글은 숨긴다.
 */
@Tag(name = "Board", description = "전체 게시판 · 방 게시판: 피드 · 글 · 댓글 · 좋아요")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BoardController {

    private final BoardService boardService;
    private final CommentService commentService;

    // ---------- 게시판 ----------

    @Operation(summary = "내 게시판 목록", description = "전체 게시판(type=ALL)이 맨 앞, 그다음 지금 있는 방의 게시판(type=STAGE)")
    @GetMapping("/boards")
    public List<BoardResponse> myBoards(@AuthenticationPrincipal AuthMember me) {
        return boardService.myBoards(me.memberId());
    }

    // ---------- 전체 게시판 ----------
    // "/boards/all/..." 이 "/boards/{stageId}/..." 보다 구체적인 경로라 Spring 이 이쪽을 먼저 고른다

    @Operation(summary = "전체 게시판 피드", description = "ACTIVE 회원 누구나. 최신순, 다음 묶음은 cursor = nextCursor")
    @GetMapping("/boards/all/posts")
    public FeedResponse allBoardFeed(@AuthenticationPrincipal AuthMember me,
                                     @RequestParam(required = false) Long cursor,
                                     @RequestParam(required = false) Integer size) {
        return boardService.feed(me.memberId(), null, cursor, size);
    }

    @Operation(summary = "전체 게시판 글 쓰기", description = "본문만, 500자까지. 작성자가 지금 있는 단계(N단계)가 함께 표시된다")
    @PostMapping("/boards/all/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse writeToAllBoard(@AuthenticationPrincipal AuthMember me,
                                        @Valid @RequestBody PostRequest request) {
        return boardService.write(me.memberId(), null, request.getContent());
    }

    // ---------- 방 게시판 ----------

    @Operation(summary = "피드", description = "최신순. 다음 묶음은 cursor = 응답의 nextCursor. size 기본 20, 최대 50")
    @GetMapping("/boards/{stageId}/posts")
    public FeedResponse feed(@AuthenticationPrincipal AuthMember me,
                             @PathVariable Long stageId,
                             @RequestParam(required = false) Long cursor,
                             @RequestParam(required = false) Integer size) {
        return boardService.feed(me.memberId(), stageId, cursor, size);
    }

    // ---------- 글 ----------

    @Operation(summary = "글 쓰기", description = "본문만, 500자까지")
    @PostMapping("/boards/{stageId}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse write(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                              @Valid @RequestBody PostRequest request) {
        return boardService.write(me.memberId(), stageId, request.getContent());
    }

    @Operation(summary = "글 수정", description = "작성자 본인만")
    @PatchMapping("/posts/{postId}")
    public PostResponse edit(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId,
                             @Valid @RequestBody PostRequest request) {
        return boardService.edit(me.memberId(), postId, request.getContent());
    }

    @Operation(summary = "글 삭제", description = "작성자 본인 또는 관리자")
    @DeleteMapping("/posts/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId) {
        boardService.delete(me, postId);
    }

    // ---------- 좋아요 ----------

    @Operation(summary = "좋아요", description = "여러 번 보내도 한 번만 반영 (멱등)")
    @PutMapping("/posts/{postId}/like")
    public LikeResponse like(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId) {
        return boardService.like(me.memberId(), postId);
    }

    @Operation(summary = "좋아요 취소", description = "안 눌렀어도 성공 (멱등)")
    @DeleteMapping("/posts/{postId}/like")
    public LikeResponse unlike(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId) {
        return boardService.unlike(me.memberId(), postId);
    }

    // ---------- 댓글 ----------

    @Operation(summary = "댓글 목록", description = "오래된 순. 다음 묶음은 cursor = nextCursor")
    @GetMapping("/posts/{postId}/comments")
    public CommentPageResponse comments(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId,
                                        @RequestParam(required = false) Long cursor,
                                        @RequestParam(required = false) Integer size) {
        return commentService.list(me.memberId(), postId, cursor, size);
    }

    @Operation(summary = "댓글 쓰기", description = "300자까지")
    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse writeComment(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId,
                                        @Valid @RequestBody CommentRequest request) {
        return commentService.write(me.memberId(), postId, request.getContent());
    }

    @Operation(summary = "댓글 삭제", description = "작성자 본인 또는 관리자")
    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@AuthenticationPrincipal AuthMember me, @PathVariable Long commentId) {
        commentService.delete(me, commentId);
    }
}
