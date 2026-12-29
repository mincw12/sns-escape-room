package com.single.snsanimal.achievement;

import com.single.snsanimal.board.CommentRepository;
import com.single.snsanimal.board.CommentWrittenEvent;
import com.single.snsanimal.board.PostLikeRepository;
import com.single.snsanimal.board.PostLikedEvent;
import com.single.snsanimal.board.PostWrittenEvent;
import com.single.snsanimal.stage.QuestionAskedEvent;
import com.single.snsanimal.stage.StageEscapedEvent;
import com.single.snsanimal.stage.TurtleSoupQuestionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AchievementEventListenerTest {

    private static final LocalDateTime NOON = LocalDateTime.of(2026, 12, 2, 12, 0);

    @Mock AchievementService achievementService;
    @Mock CommentRepository commentRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock TurtleSoupQuestionRepository turtleSoupQuestionRepository;
    @Mock com.single.snsanimal.mystery.EndingCollection endingCollection;
    @InjectMocks AchievementEventListener listener;

    // ---------- 진행 ----------

    @Test
    void 일부_1단계_4단계_마지막_방을_탈출하면_진행_업적() {
        listener.onEscaped(new StageEscapedEvent(1L, 1, 1, false, NOON));
        listener.onEscaped(new StageEscapedEvent(1L, 1, 4, false, NOON));
        listener.onEscaped(new StageEscapedEvent(1L, 1, 7, true, NOON));

        verify(achievementService).grant(1L, Achievement.FIRST_STEP, NOON);
        verify(achievementService).grant(1L, Achievement.HALFWAY, NOON);
        verify(achievementService).grant(1L, Achievement.PART1_CLEAR, NOON);
    }

    @Test
    void 다른_단계나_다른_부는_진행_업적이_없다() {
        listener.onEscaped(new StageEscapedEvent(1L, 1, 2, false, NOON));
        listener.onEscaped(new StageEscapedEvent(1L, 2, 1, true, NOON)); // 2부 1단계 · 2부 마지막

        verifyNoInteractions(achievementService);
    }

    @Test
    void 자정부터_새벽_4시_전까지_탈출하면_한밤의_탈출() {
        LocalDateTime late = LocalDateTime.of(2026, 12, 2, 3, 59);
        LocalDateTime dawn = LocalDateTime.of(2026, 12, 2, 4, 0);

        listener.onEscaped(new StageEscapedEvent(1L, 1, 2, false, late));
        listener.onEscaped(new StageEscapedEvent(2L, 1, 2, false, dawn));

        verify(achievementService).grant(1L, Achievement.MIDNIGHT_ESCAPE, late);
        verify(achievementService, never()).grant(2L, Achievement.MIDNIGHT_ESCAPE, dawn);
    }

    // ---------- 소통 ----------

    @Test
    void 글을_쓰면_첫_글() {
        listener.onPostWritten(new PostWrittenEvent(1L, NOON));

        verify(achievementService).grant(1L, Achievement.FIRST_POST, NOON);
    }

    @Test
    void 댓글은_첫_댓글이고_지우지_않은_댓글이_10개면_수다쟁이() {
        given(commentRepository.countByMemberIdAndDeletedAtIsNull(1L)).willReturn(9L, 10L);

        listener.onCommentWritten(new CommentWrittenEvent(1L, NOON));
        verify(achievementService, never()).grant(1L, Achievement.COMMENTS_10, NOON);

        listener.onCommentWritten(new CommentWrittenEvent(1L, NOON));
        verify(achievementService).grant(1L, Achievement.COMMENTS_10, NOON);
        verify(achievementService, times(2)).grant(1L, Achievement.FIRST_COMMENT, NOON); // 두 번째는 DB 가 무시
    }

    @Test
    void 남에게_받은_좋아요가_10개면_글쓴이에게_인기_글쓴이() {
        given(postLikeRepository.countReceivedByAuthor(1L)).willReturn(10L);

        listener.onPostLiked(new PostLikedEvent(1L, 2L, NOON));

        verify(achievementService).grant(1L, Achievement.LIKES_RECEIVED_10, NOON);
    }

    @Test
    void 자기_글에_자기가_누른_좋아요는_세지_않는다() {
        listener.onPostLiked(new PostLikedEvent(1L, 1L, NOON));

        verify(postLikeRepository, never()).countReceivedByAuthor(anyLong());
        verifyNoInteractions(achievementService);
    }

    // ---------- 숨은 업적 ----------

    @Test
    void 질문을_100번_하면_질문왕() {
        given(turtleSoupQuestionRepository.countByMemberId(1L)).willReturn(99L, 100L);

        listener.onQuestionAsked(new QuestionAskedEvent(1L, NOON));
        verify(achievementService, never()).grant(any(), any(), any());

        listener.onQuestionAsked(new QuestionAskedEvent(1L, NOON));
        verify(achievementService).grant(1L, Achievement.QUESTIONS_100, NOON);
    }

    @Test
    void 머더_미스터리_사건의_엔딩을_모두_모으면_모든_결말() {
        given(endingCollection.of(1L, 9L)).willReturn(
                new com.single.snsanimal.mystery.dto.MysteryEndingsResponse(9L, 3, 4, java.util.List.of()),
                new com.single.snsanimal.mystery.dto.MysteryEndingsResponse(9L, 4, 4, java.util.List.of()));

        listener.onMysteryFinished(new com.single.snsanimal.mystery.MysteryFinishedEvent(1L, 9L, NOON));
        verify(achievementService, never()).grant(any(), any(), any());

        listener.onMysteryFinished(new com.single.snsanimal.mystery.MysteryFinishedEvent(1L, 9L, NOON));
        verify(achievementService).grant(1L, Achievement.ALL_ENDINGS, NOON);
    }

    @Test
    void 엔딩이_없는_사건은_모든_결말이_아니다() {
        given(endingCollection.of(1L, 9L))
                .willReturn(new com.single.snsanimal.mystery.dto.MysteryEndingsResponse(9L, 0, 0, java.util.List.of()));

        listener.onMysteryFinished(new com.single.snsanimal.mystery.MysteryFinishedEvent(1L, 9L, NOON));

        verify(achievementService, never()).grant(any(), any(), any());
    }

    @Test
    void 엔딩이_하나뿐인_사건은_깨도_모든_결말이_아니다() {
        given(endingCollection.of(1L, 9L))
                .willReturn(new com.single.snsanimal.mystery.dto.MysteryEndingsResponse(9L, 1, 1, java.util.List.of()));

        listener.onMysteryFinished(new com.single.snsanimal.mystery.MysteryFinishedEvent(1L, 9L, NOON));

        verify(achievementService, never()).grant(any(), any(), any());
    }
}
