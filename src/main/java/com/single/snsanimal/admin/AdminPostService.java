package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminCommentResponse;
import com.single.snsanimal.admin.dto.AdminPostResponse;
import com.single.snsanimal.admin.dto.PageResponse;
import com.single.snsanimal.board.ChatRoom;
import com.single.snsanimal.board.Comment;
import com.single.snsanimal.board.CommentRepository;
import com.single.snsanimal.board.Post;
import com.single.snsanimal.board.PostRepository;
import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 관리자: 게시글·댓글 보기와 삭제 (PLAN.md 4장 관리자 페이지).
 * 일반 화면과 달리 숨김 글·숨김 댓글(진행 중에 쓰고 작성자가 단계를 깬 것)까지 모두 보여 준다.
 * 지우는 작업은 작업 기록에 남긴다 (글 내용 앞부분도 함께 — 지운 뒤에도 무엇을 지웠는지 알 수 있게).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminPostService {

    static final Set<String> KINDS = Set.of("ALL", "STAGE", "REVIEW");
    private static final int LOG_CONTENT_PREVIEW = 100;

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final MemberRepository memberRepository;
    private final AdminActionLogRepository adminActionLogRepository;
    private final Clock clock;

    /** @param kind ALL / STAGE / REVIEW / null(전부) */
    public PageResponse<AdminPostResponse> posts(String kind, Long memberId, String keyword, Pageable pageable) {
        if (kind != null && !KINDS.contains(kind)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Page<Post> page = postRepository.findForAdmin(kind, memberId, AdminMemberService.likePattern(keyword), pageable);
        List<AdminPostResponse> content = page.getContent().stream().map(AdminPostService::toResponse).toList();
        return new PageResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /** 글의 댓글 전부 (숨김 댓글 포함, 오래된 순) */
    public List<AdminCommentResponse> comments(Long postId) {
        activePost(postId);
        return commentRepository.findAllActiveByPostId(postId).stream()
                .map(c -> new AdminCommentResponse(c.getId(), postId, c.getMember().getId(), c.getMember().getLoginId(),
                        c.getMember().getNickname(), c.getContent(), c.isSpoiler(), c.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void deletePost(Long adminId, Long postId, String reason) {
        Post post = activePost(postId);
        post.delete(now());
        log(adminId, AdminActionLog.Action.DELETE_POST, AdminActionLog.TargetType.POST, postId,
                detail(post.getMember(), post.getContent(), reason));
    }

    @Transactional
    public void deleteComment(Long adminId, Long commentId, String reason) {
        Comment comment = commentRepository.findActiveById(commentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
        comment.delete(now());
        log(adminId, AdminActionLog.Action.DELETE_COMMENT, AdminActionLog.TargetType.COMMENT, commentId,
                detail(comment.getMember(), comment.getContent(), reason));
    }

    private Post activePost(Long postId) {
        return postRepository.findActiveById(postId)
                .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
    }

    private void log(Long adminId, AdminActionLog.Action action, AdminActionLog.TargetType type, Long targetId, String detail) {
        adminActionLogRepository.save(
                AdminActionLog.of(memberRepository.getReferenceById(adminId), action, type, targetId, detail));
    }

    /** 기록: 작성자 아이디, 내용 앞부분, 사유 */
    private static String detail(Member author, String content, String reason) {
        String preview = content.length() <= LOG_CONTENT_PREVIEW ? content : content.substring(0, LOG_CONTENT_PREVIEW) + "…";
        String why = reason == null || reason.isBlank() ? "" : " · " + reason.strip();
        return author.getLoginId() + ": " + preview + why;
    }

    private static AdminPostResponse toResponse(Post p) {
        ChatRoom room = p.getRoom();
        String board = room == null ? "ALL" : room.getKind().name();
        Member author = p.getMember();
        return new AdminPostResponse(p.getId(), board, room == null ? null : roomName(room), author.getId(), author.getLoginId(), author.getNickname(), p.getTitle(), p.getContent(),
                p.isSpoiler(), p.getCreatedAt(), p.getEditedAt());
    }

    /** '열세 시 · 3단계', '열세 시 · 1부 후기', '이름 없는 숫자 · 후기' */
    private static String roomName(ChatRoom room) {
        String where = room.isStage() ? room.getStage().getStageNo() + "단계"
                : room.themeKind() == ThemeKind.ESCAPE ? room.getPartNo() + "부 후기" : "후기";
        return room.getTheme().getTitle() + " · " + where;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
