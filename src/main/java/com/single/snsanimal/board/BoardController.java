package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.BoardResponse;
import com.single.snsanimal.board.dto.CommentPageResponse;
import com.single.snsanimal.board.dto.CommentRequest;
import com.single.snsanimal.board.dto.CommentResponse;
import com.single.snsanimal.board.dto.FeedResponse;
import com.single.snsanimal.board.dto.LikeResponse;
import com.single.snsanimal.board.dto.PostRequest;
import com.single.snsanimal.admin.dto.PageResponse;
import com.single.snsanimal.board.dto.PostDetailResponse;
import com.single.snsanimal.board.dto.PostResponse;
import com.single.snsanimal.board.dto.PostSummaryResponse;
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
 * 게시판 (전체 게시판 + 1부 채팅방). 모두 ACTIVE 회원만 (SecurityConfig: /api/** 기본 규칙),
 * 1단계를 깬 회원만, 채팅방은 진행 단계에 따라 열린다 (BoardAccessPolicy, PLAN.md 6장).
 */
@Tag(name = "Board", description = "전체 게시판 · 1부 채팅방: 피드 · 글 · 댓글 · 좋아요")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BoardController {

    private final BoardService boardService;
    private final CommentService commentService;

    // ---------- 게시판 ----------

    @Operation(summary = "내 게시판 목록", description = """
            전체 게시판(ALL)이 맨 앞, 그다음 1부 채팅방: 들어간 적 있는 단계의 채팅방(STAGE, cleared = 내가 깼는지),
            다 깬 부의 후기 채팅방(REVIEW). 튜토리얼에는 채팅방이 없다. BOARD_005 1단계 전""")
    @GetMapping("/boards")
    public List<BoardResponse> myBoards(@AuthenticationPrincipal AuthMember me) {
        return boardService.myBoards(me.memberId());
    }

    // ---------- 전체 게시판 ----------
    // "/boards/all/..." 이 "/boards/{stageId}/..." 보다 구체적인 경로라 Spring 이 이쪽을 먼저 고른다

    @Operation(summary = "전체 게시판 목록", description = """
            글 게시판 형식: 제목 · 작성자 · 댓글 수 · 조회수 · 작성일 (본문은 상세에서). 1단계를 깬 회원 누구나.
            최신순, 한 쪽 20개. page 는 0부터 (범위를 넘으면 빈 목록 + totalPages)""")
    @GetMapping("/boards/all/posts")
    public PageResponse<PostSummaryResponse> allBoardPage(@AuthenticationPrincipal AuthMember me,
                                                          @RequestParam(defaultValue = "0") int page) {
        return boardService.allBoardPage(me.memberId(), page);
    }

    @Operation(summary = "전체 게시판 글 쓰기", description = """
            제목(필수, 50자, BOARD_008) + 본문(500자). 제목·본문 모두 모든 방의 정답으로 스포 필터 (BOARD_006)""")
    @PostMapping("/boards/all/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse writeToAllBoard(@AuthenticationPrincipal AuthMember me,
                                        @Valid @RequestBody PostRequest request) {
        return boardService.write(me.memberId(), BoardRef.all(), request.getTitle(), request.getContent());
    }

    // ---------- 1부 채팅방: 후기 채팅방 ----------

    @Operation(summary = "후기 채팅방 피드", description = "그 부를 다 깬 사람만. 가리지 않는다")
    @GetMapping("/boards/review/{partNo}/posts")
    public FeedResponse reviewFeed(@AuthenticationPrincipal AuthMember me, @PathVariable Integer partNo,
                                   @RequestParam(required = false) Long cursor,
                                   @RequestParam(required = false) Integer size) {
        return boardService.feed(me.memberId(), BoardRef.review(partNo), cursor, size, false);
    }

    @Operation(summary = "후기 채팅방 글 쓰기", description = "본문만, 500자까지. 스포 필터 없음")
    @PostMapping("/boards/review/{partNo}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse writeToReview(@AuthenticationPrincipal AuthMember me, @PathVariable Integer partNo,
                                      @Valid @RequestBody PostRequest request) {
        return boardService.write(me.memberId(), BoardRef.review(partNo), null, request.getContent());
    }

    // ---------- 머더 미스터리 사건 후기 방 ----------

    @Operation(summary = "머더 미스터리 후기 방 피드", description = """
            그 사건을 한 번이라도 끝낸 사람만 (방탈출 튜토리얼과 상관없이, 아니면 BOARD_ACCESS_DENIED).
            글 · 댓글은 늘 스포 — 진실 엔딩을 본 사람과 쓴 사람에게만 바로 보이고 나머지는 masked""")
    @GetMapping("/boards/mystery/{caseId}/posts")
    public FeedResponse mysteryReviewFeed(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId,
                                          @RequestParam(required = false) Long cursor,
                                          @RequestParam(required = false) Integer size) {
        return boardService.feed(me.memberId(), BoardRef.mystery(caseId), cursor, size, false);
    }

    @Operation(summary = "머더 미스터리 후기 방 글 쓰기", description = "본문만, 500자까지. 늘 스포 글 (스포 필터 없음)")
    @PostMapping("/boards/mystery/{caseId}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse writeToMysteryReview(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId,
                                             @Valid @RequestBody PostRequest request) {
        return boardService.write(me.memberId(), BoardRef.mystery(caseId), null, request.getContent());
    }

    // ---------- 1부 채팅방: 단계별 채팅방 ----------

    @Operation(summary = "단계별 채팅방 피드", description = """
            그 단계에 들어간 사람만 (진행 중이든 깼든). 최신순, 다음 묶음은 cursor = nextCursor. size 기본 20, 최대 50.
            진행 중에 쓰고 그 단계를 깬 사람의 글은 숨긴다 (본인에게만 hiddenFromOthers 로 보인다).
            스포글(깬 뒤에 쓴 글)은 그 단계를 못 깬 사람에게 masked = true. hideSpoilers = true 면 스포글을 뺀다""")
    @GetMapping("/boards/{stageId}/posts")
    public FeedResponse feed(@AuthenticationPrincipal AuthMember me,
                             @PathVariable Long stageId,
                             @RequestParam(required = false) Long cursor,
                             @RequestParam(required = false) Integer size,
                             @RequestParam(defaultValue = "false") boolean hideSpoilers) {
        return boardService.feed(me.memberId(), BoardRef.stage(stageId), cursor, size, hideSpoilers);
    }

    // ---------- 글 ----------

    @Operation(summary = "글 상세", description = """
            제목·본문·좋아요·댓글 수 + 조회수. 전체 게시판 글은 연 사람의 조회 기록을 남긴다
            (한 사람당 한 번, 작성자 본인 제외). 1부 채팅방 글은 viewCount = 0. 숨겨진 글·못 들어가는 게시판 글은 BOARD_002·001""")
    @GetMapping("/posts/{postId}")
    public PostDetailResponse detail(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId) {
        return boardService.detail(me.memberId(), postId);
    }

    @Operation(summary = "단계별 채팅방 글 쓰기", description = """
            본문만, 500자까지. 그 단계를 이미 깼으면 자동으로 스포글이 된다.
            진행 중인 사람의 글에는 그 방 정답으로 스포 필터 (BOARD_006)""")
    @PostMapping("/boards/{stageId}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse write(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                              @Valid @RequestBody PostRequest request) {
        return boardService.write(me.memberId(), BoardRef.stage(stageId), null, request.getContent());
    }

    @Operation(summary = "글 수정", description = "작성자 본인만. 전체 게시판 글은 제목도 같이 보낸다 (필수)")
    @PatchMapping("/posts/{postId}")
    public PostResponse edit(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId,
                             @Valid @RequestBody PostRequest request) {
        return boardService.edit(me.memberId(), postId, request.getTitle(), request.getContent());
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

    @Operation(summary = "댓글 목록", description = "오래된 순. 다음 묶음은 cursor = nextCursor. hideSpoilers=true 면 스포 댓글을 뺀다")
    @GetMapping("/posts/{postId}/comments")
    public CommentPageResponse comments(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId,
                                        @RequestParam(required = false) Long cursor,
                                        @RequestParam(required = false) Integer size,
                                        @RequestParam(defaultValue = "false") boolean hideSpoilers) {
        return commentService.list(me.memberId(), postId, cursor, size, hideSpoilers);
    }

    @Operation(summary = "댓글 · 답글 쓰기", description = "300자까지. parentId 가 있으면 그 댓글에 답글 (한 단계만, 답글에 달면 같은 맨 위 댓글 아래로). COMMENT_NOT_FOUND = 같은 글에 없는 댓글")
    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse writeComment(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId,
                                        @Valid @RequestBody CommentRequest request) {
        return commentService.write(me.memberId(), postId, request.getContent(), request.getParentId());
    }

    @Operation(summary = "댓글 삭제", description = "작성자 본인 또는 관리자")
    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@AuthenticationPrincipal AuthMember me, @PathVariable Long commentId) {
        commentService.delete(me, commentId);
    }
}
