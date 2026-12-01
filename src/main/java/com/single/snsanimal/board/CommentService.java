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
        Post post = boardService.findAccessiblePost(memberId, postId);
        sanctionPolicy.assertCanWrite(memberId); // 관리자 제재 (글쓰기 금지·계정 정지)
        String text = content.strip();
        boolean spoiler = post.boardRef().isStage() && accessPolicy.hasCleared(memberId, post.getBoardStageId());
        if (!spoiler) {
            boardService.assertNoSpoiler(post, text);
        }
        Comment comment = commentRepository.save(
                Comment.write(post, memberRepository.getReferenceById(memberId), text, spoiler));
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
