package com.single.snsanimal.board;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.SanctionPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 답글 (V15): 한 단계만, 같은 글의 댓글에만 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CommentReplyTest {

    private static final Long ME = 1L;

    @Mock CommentRepository commentRepository;
    @Mock PostRepository postRepository;
    @Mock MemberRepository memberRepository;
    @Mock BoardService boardService;
    @Mock BoardAccessPolicy accessPolicy;
    @Mock BoardViewAssembler assembler;
    @Mock SanctionPolicy sanctionPolicy;
    @Mock ApplicationEventPublisher events;
    CommentService commentService;
    Member me;
    Post post;
    Post otherPost;

    @BeforeEach
    void setUp() {
        commentService = new CommentService(commentRepository, postRepository, memberRepository, boardService,
                accessPolicy, assembler, sanctionPolicy, Clock.systemDefaultZone(), events);
        me = Member.signup("user1", "user1@test.com", "hash", "user1");
        ReflectionTestUtils.setField(me, "id", ME);
        post = Post.writeToAllBoard(me, "제목", "본문");
        ReflectionTestUtils.setField(post, "id", 10L);
        otherPost = Post.writeToAllBoard(me, "다른 글", "본문");
        ReflectionTestUtils.setField(otherPost, "id", 20L);
        given(boardService.findAccessiblePost(ME, 10L)).willReturn(post);
        given(memberRepository.getReferenceById(ME)).willReturn(me);
        given(commentRepository.save(any(Comment.class))).willAnswer(invocation -> invocation.getArgument(0));
    }

    private static Comment comment(Post post, Long id, Long parentId) {
        Comment comment = Comment.write(post, post.getMember(), "댓글 " + id);
        ReflectionTestUtils.setField(comment, "id", id);
        ReflectionTestUtils.setField(comment, "parentId", parentId);
        return comment;
    }

    private Comment saved() {
        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void 댓글에_답글을_단다() {
        given(commentRepository.findActiveById(100L)).willReturn(Optional.of(comment(post, 100L, null)));

        commentService.write(ME, 10L, "  저도요  ", 100L);

        Comment reply = saved();
        assertThat(reply.getParentId()).isEqualTo(100L);
        assertThat(reply.isReply()).isTrue();
        assertThat(reply.getContent()).isEqualTo("저도요");
    }

    @Test
    void 답글에_달면_같은_맨_위_댓글_아래로_한_단계만() {
        given(commentRepository.findActiveById(101L)).willReturn(Optional.of(comment(post, 101L, 100L)));

        commentService.write(ME, 10L, "저도요", 101L);

        assertThat(saved().getParentId()).isEqualTo(100L);
    }

    @Test
    void 부모_없이_쓰면_맨_위_댓글() {
        commentService.write(ME, 10L, "첫 댓글", null);

        assertThat(saved().getParentId()).isNull();
    }

    @Test
    void 다른_글의_댓글이나_지운_댓글에는_답글을_달_수_없다() {
        given(commentRepository.findActiveById(200L)).willReturn(Optional.of(comment(otherPost, 200L, null)));
        given(commentRepository.findActiveById(300L)).willReturn(Optional.empty()); // 지웠거나 없음

        for (Long parentId : new Long[]{200L, 300L}) {
            assertThatThrownBy(() -> commentService.write(ME, 10L, "답글", parentId))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.COMMENT_NOT_FOUND);
        }
        verify(commentRepository, never()).save(any());
    }

    @Test
    void 답글도_스포_검사를_한다() {
        given(commentRepository.findActiveById(100L)).willReturn(Optional.of(comment(post, 100L, null)));

        commentService.write(ME, 10L, "저도요", 100L);

        verify(boardService).assertNoSpoiler(post, "저도요");
        verify(sanctionPolicy).assertCanWrite(ME);
    }
}
