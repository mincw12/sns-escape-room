package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.CommentPageResponse;
import com.single.snsanimal.board.dto.CommentResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** 댓글: 목록(오래된 순, 더보기) · 작성 · 삭제. 글이 있는 게시판에 들어갈 수 있고 글이 숨겨지지 않아야 한다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final MemberRepository memberRepository;
    private final BoardService boardService;
    private final BoardAccessPolicy accessPolicy;
    private final SpoilerRuleFilter spoilerFilter;
    private final BoardViewAssembler assembler;
    private final Clock clock;

    public CommentPageResponse list(Long memberId, Long postId, Long cursor, Integer size) {
        boardService.findAccessiblePost(memberId, postId);
        int pageSize = BoardService.pageSize(size);
        List<Comment> found = commentRepository.findPage(postId, cursor, Limit.of(pageSize + 1));

        boolean hasNext = found.size() > pageSize;
        List<Comment> page = hasNext ? found.subList(0, pageSize) : found;
        Long nextCursor = hasNext ? page.get(page.size() - 1).getId() : null;
        return new CommentPageResponse(assembler.comments(page, memberId), nextCursor, hasNext);
    }

    @Transactional
    public CommentResponse write(Long memberId, Long postId, String content) {
        Post post = boardService.findAccessiblePost(memberId, postId);
        spoilerFilter.assertNoSpoiler(post.getBoardStageId(), content);
        Comment comment = commentRepository.save(
                Comment.write(post, memberRepository.getReferenceById(memberId), content.strip()));
        return assembler.comment(comment, memberId);
    }

    /** 삭제는 작성자 본인 또는 관리자 */
    @Transactional
    public void delete(AuthMember viewer, Long commentId) {
        Comment comment = commentRepository.findActiveById(commentId)
                .filter(c -> !c.getPost().isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
        if (viewer.role() != MemberRole.ADMIN) {
            accessPolicy.assertCanAccess(viewer.memberId(), comment.getPost().getBoardStageId());
            if (!comment.isWrittenBy(viewer.memberId())) {
                throw new BusinessException(ErrorCode.NOT_AUTHOR);
            }
        }
        comment.delete(LocalDateTime.now(clock));
    }
}
