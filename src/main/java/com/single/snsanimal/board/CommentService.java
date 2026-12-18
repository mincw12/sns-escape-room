package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.CommentPageResponse;
import com.single.snsanimal.board.dto.CommentResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.SanctionPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 댓글: 목록(오래된 순, 더보기) · 작성 · 삭제. 글이 있는 게시판에 들어갈 수 있고 글이 숨겨지지 않아야 한다.
 * 단계별 채팅방 글의 댓글은 글과 같은 규칙 (깬 뒤에 단 댓글은 스포, 진행 중에 단 댓글은 깨면 숨김).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final MemberRepository memberRepository;
    private final BoardService boardService;
    private final BoardAccessPolicy accessPolicy;
    private final BoardViewAssembler assembler;
    private final SanctionPolicy sanctionPolicy;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    /** @param hideSpoilers 스포 댓글(깬 뒤에 단 댓글)을 아예 뺄지 ('스포글 숨기기' 버튼) */
    public CommentPageResponse list(Long memberId, Long postId, Long cursor, Integer size, boolean hideSpoilers) {
        boardService.findAccessiblePost(memberId, postId);
        int pageSize = BoardService.pageSize(size);
        List<Comment> found = commentRepository.findPage(postId, memberId, hideSpoilers, cursor, Limit.of(pageSize + 1));

        boolean hasNext = found.size() > pageSize;
        List<Comment> page = hasNext ? found.subList(0, pageSize) : found;
        Long nextCursor = hasNext ? page.get(page.size() - 1).getId() : null;
        return new CommentPageResponse(assembler.comments(page, memberId), nextCursor, hasNext);
    }

    @Transactional
    public CommentResponse write(Long memberId, Long postId, String content) {
        return write(memberId, postId, content, null);
    }

    /**
     * 댓글 또는 답글 쓰기. parentId 가 있으면 그 댓글에 답글을 단다 (답글의 답글은 같은 맨 위 댓글 아래로, 한 단계만).
     * 부모는 같은 글의 지워지지 않은 댓글이어야 한다 (아니면 COMMENT_NOT_FOUND). 스포 · 숨김 · 제재 규칙은 댓글과 같다
     */
    @Transactional
    public CommentResponse write(Long memberId, Long postId, String content, Long parentId) {
        Post post = boardService.findAccessiblePost(memberId, postId);
        sanctionPolicy.assertCanWrite(memberId); // 관리자 제재 (글쓰기 금지·계정 정지)
        Comment parent = parentId == null ? null : commentRepository.findActiveById(parentId)
                .filter(c -> c.getPost().getId().equals(postId))
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
        String text = content.strip();
        // 머더 미스터리 후기 방의 댓글은 늘 스포 (진실 엔딩을 본 사람에게만 바로 보인다)
        boolean spoiler = post.boardRef().isMysteryReview()
                || (post.boardRef().isStage() && accessPolicy.hasCleared(memberId, post.getBoardStageId()));
        if (!spoiler) {
            boardService.assertNoSpoiler(post, text);
        }
        var member = memberRepository.getReferenceById(memberId);
        Comment comment = commentRepository.save(parent == null
                ? Comment.write(post, member, text, spoiler)
                : Comment.reply(parent, member, text, spoiler));
        events.publishEvent(new CommentWrittenEvent(memberId, LocalDateTime.now(clock)));
        return assembler.comment(comment, memberId);
    }

    /** 삭제는 작성자 본인 또는 관리자 */
    @Transactional
    public void delete(AuthMember viewer, Long commentId) {
        Comment comment = commentRepository.findActiveById(commentId)
                .filter(c -> !c.getPost().isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
        if (viewer.role() != MemberRole.ADMIN) {
            accessPolicy.assertCanAccess(viewer.memberId(), comment.getPost().boardRef());
            if (!comment.isWrittenBy(viewer.memberId())) {
                throw new BusinessException(ErrorCode.NOT_AUTHOR);
            }
        }
        comment.delete(LocalDateTime.now(clock));
    }
}
